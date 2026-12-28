package derti.oculus.applications.bank;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * bank.db: accounts, fines, invoices and the history of every account. Every operation is one
 * transaction, so money can neither appear nor vanish halfway, and it is on the disk when the
 * method returns: the bank survives a killed server process.
 * <p>
 * Main thread only. An owner is a player's UUID, {@link #TREASURY}, or {@code name:<nick>} for an
 * imported account whose player has not joined yet.
 */
public final class BankStorage implements AutoCloseable {

    public static final String TREASURY = "treasury";
    public static final String TREASURY_NAME = "Казна";
    private static final String NAME_OWNER = "name:";

    /** The database failed; the operation was rolled back. */
    public static final class BankException extends RuntimeException {
        BankException(Throwable cause) {
            super("bank.db: " + cause.getMessage(), cause);
        }
    }

    /** One side of an operation. {@code other} is the counterparty or a note for the history. */
    public record Change(String owner, String name, long delta, String kind, String other) {
    }

    public record Entry(String kind, long amount, String other, long created) {
    }

    public record Fine(int id, String owner, String name, long amount, String reason, String issuer, long created) {
    }

    /** {@code issuer} asks {@code payer} for money. */
    public record Invoice(int id, String issuer, String issuerName, String payer, String payerName, long amount,
                          long created) {
    }

    public record Donor(String owner, String name, long amount) {
    }

    public record Account(String owner, String name, long balance) {
    }

    private interface Row<T> {
        T read(ResultSet row) throws SQLException;
    }

    private final Connection connection;

    private BankStorage(Connection connection) {
        this.connection = connection;
    }

    /** @throws BankException when the file cannot be opened */
    public static BankStorage open(Path file) {
        try {
            Class.forName("org.sqlite.JDBC");
            BankStorage storage = new BankStorage(DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath()));
            storage.createTables();
            return storage;
        } catch (SQLException | ClassNotFoundException e) {
            throw new BankException(e);
        }
    }

    /**
     * Writes a complete copy of the database, whatever the bank is doing, and checks it. For any thread.
     *
     * @param copy must not exist
     */
    public static void copy(Path database, Path copy) throws SQLException {
        try (Connection source = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
             PreparedStatement statement = source.prepareStatement("VACUUM INTO ?")) {
            statement.setString(1, copy.toAbsolutePath().toString());
            statement.execute();
        }
        try (Connection result = DriverManager.getConnection("jdbc:sqlite:" + copy.toAbsolutePath())) {
            String verdict = check(result);
            if (!verdict.equals("ok")) {
                throw new SQLException("the copy of the bank is damaged: " + verdict);
            }
        }
    }

    private static String check(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery("PRAGMA quick_check(1)")) {
            return row.next() ? row.getString(1) : "no answer";
        }
    }

    /** @return {@code ok}, or what is wrong with the file */
    public String check() {
        try {
            return check(connection);
        } catch (SQLException e) {
            throw new BankException(e);
        }
    }

    /** Accounts of players, without the treasury. */
    public int accounts() {
        return first("SELECT COUNT(*) FROM accounts WHERE owner <> ?", row -> row.getInt(1), TREASURY).orElseThrow();
    }

    private void createTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA synchronous = NORMAL");
            statement.execute("PRAGMA busy_timeout = 2000");
            statement.execute("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS accounts(
                        owner TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        balance INTEGER NOT NULL DEFAULT 0 CHECK (balance >= 0))""");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS fines(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        owner TEXT NOT NULL,
                        amount INTEGER NOT NULL CHECK (amount > 0),
                        reason TEXT NOT NULL,
                        issuer TEXT NOT NULL,
                        created INTEGER NOT NULL,
                        closed INTEGER,
                        outcome TEXT)""");
            statement.execute("CREATE INDEX IF NOT EXISTS fines_open ON fines(owner) WHERE closed IS NULL");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS invoices(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        issuer TEXT NOT NULL,
                        payer TEXT NOT NULL,
                        amount INTEGER NOT NULL CHECK (amount > 0),
                        created INTEGER NOT NULL,
                        closed INTEGER,
                        outcome TEXT)""");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS history(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        owner TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        other TEXT NOT NULL,
                        created INTEGER NOT NULL)""");
            statement.execute("CREATE INDEX IF NOT EXISTS history_owner ON history(owner, id)");
        }
    }

    // ── accounts ─────────────────────────────────────────────────

    public long balance(String owner) {
        return first("SELECT balance FROM accounts WHERE owner = ?", row -> row.getLong(1), owner).orElse(0L);
    }

    /** Finds an account by its owner's last known nick, the largest first if several people had it. */
    public Optional<Account> findByName(String name) {
        return first("SELECT owner, name, balance FROM accounts WHERE name = ? COLLATE NOCASE AND owner <> ?"
                        + " ORDER BY balance DESC LIMIT 1",
                row -> new Account(row.getString(1), row.getString(2), row.getLong(3)), name, TREASURY);
    }

    /**
     * Applies all changes or none.
     *
     * @return false when a balance would become negative; then nothing has changed
     */
    public boolean apply(Change... changes) {
        return transaction(() -> move(changes));
    }

    private boolean move(Change... changes) {
        for (Change change : changes) {
            if (change.delta() < 0 && balance(change.owner()) + change.delta() < 0) {
                return false;
            }
        }
        for (Change change : changes) {
            ensure(change.owner(), change.name());
            update("UPDATE accounts SET balance = balance + ? WHERE owner = ?", change.delta(), change.owner());
            update("INSERT INTO history(owner, kind, amount, other, created) VALUES (?, ?, ?, ?, ?)",
                    change.owner(), change.kind(), change.delta(), change.other(), System.currentTimeMillis());
        }
        return true;
    }

    private void ensure(String owner, String name) {
        update("INSERT INTO accounts(owner, name) VALUES (?, ?) ON CONFLICT(owner) DO UPDATE SET name = excluded.name",
                owner, name);
    }

    public List<Entry> history(String owner, int limit) {
        return query("SELECT kind, amount, other, created FROM history WHERE owner = ? ORDER BY id DESC LIMIT ?",
                row -> new Entry(row.getString(1), row.getLong(2), row.getString(3), row.getLong(4)), owner, limit);
    }

    public List<Donor> donors(int limit) {
        return query("SELECT a.owner, a.name, -SUM(h.amount) FROM history h JOIN accounts a ON a.owner = h.owner"
                        + " WHERE h.kind = 'donate' GROUP BY a.owner ORDER BY 3 DESC, MIN(h.id) LIMIT ?",
                row -> new Donor(row.getString(1), row.getString(2), row.getLong(3)), limit);
    }

    /**
     * Called when a player joins: keeps the nick current and hands over an imported account that was
     * known by nick only.
     */
    public void joined(String owner, String name) {
        String byName = nameOwner(name);
        transaction(() -> {
            update("UPDATE accounts SET name = ? WHERE owner = ? AND name <> ?", name, owner, name);
            if (first("SELECT 1 FROM accounts WHERE owner = ?", row -> 1, byName).isEmpty()) {
                return false;
            }
            long balance = balance(byName);
            ensure(owner, name);
            update("DELETE FROM accounts WHERE owner = ?", byName);
            update("UPDATE accounts SET balance = balance + ? WHERE owner = ?", balance, owner);
            update("UPDATE fines SET owner = ? WHERE owner = ?", owner, byName);
            update("UPDATE history SET owner = ? WHERE owner = ?", owner, byName);
            update("UPDATE invoices SET payer = ? WHERE payer = ?", owner, byName);
            return true;
        });
    }

    public static String nameOwner(String name) {
        return NAME_OWNER + name.toLowerCase(Locale.ROOT);
    }

    // ── fines ────────────────────────────────────────────────────

    public void addFine(String owner, String name, long amount, String reason, String issuer) {
        transaction(() -> {
            ensure(owner, name);
            insertFine(owner, amount, reason, issuer, System.currentTimeMillis());
            return true;
        });
    }

    private void insertFine(String owner, long amount, String reason, String issuer, long created) {
        update("INSERT INTO fines(owner, amount, reason, issuer, created) VALUES (?, ?, ?, ?, ?)",
                owner, amount, reason, issuer, created);
    }

    /** Unpaid fines, the oldest first. */
    public List<Fine> fines(String owner) {
        return fines("AND f.owner = ? ORDER BY f.id", owner);
    }

    /** Unpaid fines of everyone, the newest first. */
    public List<Fine> allFines(int limit) {
        return fines("ORDER BY f.id DESC LIMIT ?", limit);
    }

    private List<Fine> fines(String rest, Object argument) {
        return query("SELECT f.id, f.owner, a.name, f.amount, f.reason, f.issuer, f.created FROM fines f"
                        + " JOIN accounts a ON a.owner = f.owner WHERE f.closed IS NULL " + rest,
                row -> new Fine(row.getInt(1), row.getString(2), row.getString(3), row.getLong(4), row.getString(5),
                        row.getString(6), row.getLong(7)), argument);
    }

    /** Moves the money to the treasury. @return false when it is not enough or the fine is gone */
    public boolean payFine(Fine fine) {
        return transaction(() -> isOpen("fines", fine.id())
                && move(new Change(fine.owner(), fine.name(), -fine.amount(), "fine", fine.reason()),
                new Change(TREASURY, TREASURY_NAME, fine.amount(), "fine-income", fine.name()))
                && close("fines", fine.id(), "paid"));
    }

    /** Withdraws a fine without payment. @return false when it was closed before */
    public boolean pardon(int fineId) {
        return transaction(() -> isOpen("fines", fineId) && close("fines", fineId, "pardoned"));
    }

    // ── invoices ─────────────────────────────────────────────────

    public int addInvoice(String issuer, String issuerName, String payer, String payerName, long amount) {
        return transaction(() -> {
            ensure(issuer, issuerName);
            ensure(payer, payerName);
            update("INSERT INTO invoices(issuer, payer, amount, created) VALUES (?, ?, ?, ?)",
                    issuer, payer, amount, System.currentTimeMillis());
            return first("SELECT last_insert_rowid()", row -> row.getInt(1)).orElseThrow();
        });
    }

    /** Open invoices the player has to pay or has sent, the newest first. */
    public List<Invoice> invoices(String owner) {
        return invoices("(i.payer = ? OR i.issuer = ?)", owner, owner);
    }

    public Optional<Invoice> invoice(int id) {
        return invoices("i.id = ?", id).stream().findFirst();
    }

    private List<Invoice> invoices(String condition, Object... arguments) {
        return query("SELECT i.id, i.issuer, a.name, i.payer, b.name, i.amount, i.created FROM invoices i"
                        + " JOIN accounts a ON a.owner = i.issuer JOIN accounts b ON b.owner = i.payer"
                        + " WHERE i.closed IS NULL AND " + condition + " ORDER BY i.id DESC",
                row -> new Invoice(row.getInt(1), row.getString(2), row.getString(3), row.getString(4),
                        row.getString(5), row.getLong(6), row.getLong(7)), arguments);
    }

    /** @return false when it is not enough or the invoice is gone */
    public boolean payInvoice(Invoice invoice) {
        return transaction(() -> isOpen("invoices", invoice.id())
                && move(new Change(invoice.payer(), invoice.payerName(), -invoice.amount(), "invoice-out", invoice.issuerName()),
                new Change(invoice.issuer(), invoice.issuerName(), invoice.amount(), "invoice-in", invoice.payerName()))
                && close("invoices", invoice.id(), "paid"));
    }

    public boolean closeInvoice(int id) {
        return transaction(() -> isOpen("invoices", id) && close("invoices", id, "declined"));
    }

    private boolean isOpen(String table, int id) {
        return first("SELECT 1 FROM " + table + " WHERE id = ? AND closed IS NULL", row -> 1, id).isPresent();
    }

    private boolean close(String table, int id, String outcome) {
        update("UPDATE " + table + " SET closed = ?, outcome = ? WHERE id = ?", System.currentTimeMillis(), outcome, id);
        return true;
    }

    // ── import ───────────────────────────────────────────────────

    /** When and from where the old bank was imported; null if it was not. */
    public @Nullable String imported() {
        return first("SELECT value FROM meta WHERE key = 'imported'", row -> row.getString(1)).orElse(null);
    }

    /**
     * Adds everything from the old bank to what is here already, once. The totals are compared before
     * the transaction is committed.
     */
    public void importOld(OldBankReader.Data data, String source) {
        transaction(() -> {
            if (imported() != null) {
                throw new IllegalStateException("the old bank was imported before: " + imported());
            }
            long before = total();
            long finesBefore = openFines();
            for (OldBankReader.Account account : data.accounts()) {
                ensure(account.owner(), account.name());
                if (account.balance() > 0) {
                    move(new Change(account.owner(), account.name(), account.balance(), "import", ""));
                }
            }
            if (data.treasury() > 0) {
                move(new Change(TREASURY, TREASURY_NAME, data.treasury(), "import", ""));
            }
            for (OldBankReader.Fine fine : data.fines()) {
                update("INSERT INTO accounts(owner, name) VALUES (?, ?) ON CONFLICT(owner) DO NOTHING",
                        fine.owner(), fine.name());
                insertFine(fine.owner(), fine.amount(), fine.reason(), fine.issuer(), fine.created());
            }
            long expected = data.accounts().stream().mapToLong(OldBankReader.Account::balance).sum() + data.treasury();
            long expectedFines = data.fines().stream().mapToLong(OldBankReader.Fine::amount).sum();
            if (total() - before != expected || openFines() - finesBefore != expectedFines) {
                throw new IllegalStateException("the totals do not match, nothing was imported");
            }
            update("INSERT INTO meta(key, value) VALUES ('imported', ?)", source);
            return true;
        });
    }

    /** All money in the bank, the treasury included. */
    public long total() {
        return first("SELECT COALESCE(SUM(balance), 0) FROM accounts", row -> row.getLong(1)).orElseThrow();
    }

    private long openFines() {
        return first("SELECT COALESCE(SUM(amount), 0) FROM fines WHERE closed IS NULL", row -> row.getLong(1)).orElseThrow();
    }

    // ── JDBC ─────────────────────────────────────────────────────

    /** Rolls back when the work throws. Work that returns false must not have written anything. */
    private <T> T transaction(Supplier<T> work) {
        try {
            connection.setAutoCommit(false);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new BankException(e);
        }
    }

    private <T> List<T> query(String sql, Row<T> reader, Object... arguments) {
        try (PreparedStatement statement = prepare(sql, arguments); ResultSet rows = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rows.next()) {
                result.add(reader.read(rows));
            }
            return result;
        } catch (SQLException e) {
            throw new BankException(e);
        }
    }

    private <T> Optional<T> first(String sql, Row<T> reader, Object... arguments) {
        return query(sql, reader, arguments).stream().findFirst();
    }

    private void update(String sql, Object... arguments) {
        try (PreparedStatement statement = prepare(sql, arguments)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new BankException(e);
        }
    }

    private PreparedStatement prepare(String sql, Object... arguments) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < arguments.length; i++) {
            statement.setObject(i + 1, arguments[i]);
        }
        return statement;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new BankException(e);
        }
    }
}
