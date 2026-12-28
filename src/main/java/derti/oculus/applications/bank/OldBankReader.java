package derti.oculus.applications.bank;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Reads the database of the bank plugin that was used before Oculus. Its layout is not documented,
 * so tables and columns are recognised by their names. Whatever is ambiguous ends in an
 * {@link UnclearException}: asking the admin is better than losing somebody's money. Queries from
 * the config replace the guessing.
 */
public final class OldBankReader {

    /** Says in a query that the old bank had no such thing. */
    public static final String NONE = "none";

    public record Account(String owner, String name, long balance) {
    }

    public record Fine(String owner, String name, long amount, String reason, String issuer, long created) {
    }

    /** @param notes where each part was found, for the log */
    public record Data(List<Account> accounts, List<Fine> fines, long treasury, List<String> notes) {
    }

    /** Empty queries mean "find it yourself". */
    public record Queries(String accounts, String fines, String treasury) {
    }

    public static final class UnclearException extends Exception {
        UnclearException(String message) {
            super(message);
        }
    }

    private record Table(String name, List<String> columns, List<Map<String, @Nullable Object>> rows) {

        /** The first of the names the table has. */
        @Nullable String column(List<String> names) {
            return names.stream().filter(columns::contains).findFirst().orElse(null);
        }
    }

    private static final Pattern IGNORED = Pattern.compile(
            ".*(hist|log|trans|operat|cooldown|session|setting|config|version|migrat|notif).*");
    private static final Pattern FINES = Pattern.compile(".*(fine|penalt|shtraf|штраф|debt).*");
    private static final Pattern TREASURY = Pattern.compile(".*(treasur|kazna|казн|fund|budget).*");
    private static final Pattern NICK = Pattern.compile("[\\p{L}0-9_.*-]{1,32}");

    private static final List<String> IDS = List.of("uuid", "player_uuid", "playeruuid", "owner_uuid", "user_uuid",
            "target_uuid", "player_id", "playerid", "owner", "target", "user", "user_id", "player", "id");
    private static final List<String> NAMES = List.of("player_name", "playername", "username", "user_name", "nickname",
            "nick", "target_name", "owner_name", "name", "player", "owner", "user", "target");
    private static final List<String> BALANCES = List.of("balance", "bal", "money", "ar", "diamonds", "diamond_ore",
            "ores", "ore", "coins", "credits", "deposit", "amount", "value", "total", "sum");
    private static final List<String> FINE_AMOUNTS = List.of("amount", "fine_amount", "fine", "sum", "value", "balance", "ar",
            "price", "cost", "debt");
    private static final List<String> FINE_COLUMNS = List.of("fine", "fines", "fine_amount", "unpaid_fine", "penalty", "debt");
    private static final List<String> REASONS = List.of("reason", "comment", "description", "note");
    private static final List<String> ISSUERS = List.of("issuer_name", "issuer", "issued_by", "admin", "admin_name",
            "moderator", "staff", "by", "author");
    private static final List<String> DATES = List.of("created", "created_at", "issued_at", "date", "time", "timestamp");
    private static final List<String> PAID = List.of("paid", "is_paid", "payed", "paid_at", "closed", "resolved", "status", "state");
    private static final Set<String> UNPAID_WORDS = Set.of("0", "false", "no", "unpaid", "active", "pending", "open", "new",
            "не оплачен", "неоплачен");
    private static final Set<String> PAID_WORDS = Set.of("1", "true", "yes", "paid", "payed", "closed", "resolved", "done",
            "cancelled", "canceled", "оплачен");
    private static final Set<String> TREASURY_OWNERS = Set.of("treasury", "kazna", "казна", "server", "bank", "state",
            "__treasury__", "#treasury", new UUID(0, 0).toString());

    private final Connection connection;
    private final Queries queries;
    private final List<String> notes = new ArrayList<>();
    private final Map<String, Table> tables = new LinkedHashMap<>();
    private long treasuryAccount = -1L;
    private @Nullable Table accountsTable;

    private OldBankReader(Connection connection, Queries queries) {
        this.connection = connection;
        this.queries = queries;
    }

    /**
     * @param file a copy: SQLite may finish an interrupted write when it opens the file
     * @throws UnclearException with an explanation and the layout of the file
     */
    public static Data read(Path file, Queries queries) throws SQLException, UnclearException {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath())) {
            OldBankReader reader = new OldBankReader(connection, queries);
            reader.loadTables();
            try {
                List<Account> accounts = reader.accounts();
                List<Fine> fines = reader.fines(accounts);
                long treasury = reader.treasury();
                return new Data(accounts, fines, treasury, reader.notes);
            } catch (UnclearException e) {
                throw new UnclearException(e.getMessage() + "\n" + reader.layout());
            }
        }
    }

    // ── accounts ─────────────────────────────────────────────────

    private List<Account> accounts() throws SQLException, UnclearException {
        Table table;
        if (!queries.accounts().isEmpty()) {
            List<List<@Nullable Object>> rows = run(queries.accounts());
            List<Account> result = new ArrayList<>();
            for (List<@Nullable Object> row : rows) {
                if (row.size() < 2) {
                    throw new UnclearException("accounts-query must return the owner, optionally the nick, and the balance");
                }
                addAccount(result, row.getFirst(), row.size() > 2 ? row.get(1) : null, row.getLast());
            }
            notes.add("accounts: accounts-query, " + result.size());
            return unique(result);
        }
        List<Table> found = tables.values().stream()
                .filter(t -> !matches(IGNORED, t) && !matches(FINES, t) && !matches(TREASURY, t))
                .filter(t -> t.column(BALANCES) != null && (t.column(IDS) != null || t.column(NAMES) != null))
                .toList();
        if (found.size() > 1) {
            List<Table> named = found.stream().filter(t -> t.columns().contains("balance")).toList();
            found = named.size() == 1 ? named : found;
        }
        if (found.size() != 1) {
            throw new UnclearException(found.isEmpty() ? "No table with accounts was recognised"
                    : "Several tables look like accounts: " + String.join(", ", found.stream().map(Table::name).toList()));
        }
        table = found.getFirst();
        accountsTable = table;
        String balance = table.column(BALANCES);
        List<Account> result = new ArrayList<>();
        for (Map<String, @Nullable Object> row : table.rows()) {
            addAccount(result, owner(table, row), name(table, row), row.get(balance));
        }
        notes.add("accounts: table " + table.name() + ", column " + balance + ", " + result.size());
        return unique(result);
    }

    private void addAccount(List<Account> accounts, @Nullable Object rawOwner, @Nullable Object rawName, @Nullable Object rawBalance)
            throws UnclearException {
        long balance = number(rawBalance, "balance of " + rawOwner);
        String text = String.valueOf(rawOwner).trim().toLowerCase(Locale.ROOT);
        if (TREASURY_OWNERS.contains(text)) {
            treasuryAccount = Math.max(0L, treasuryAccount) + balance;
            return;
        }
        String owner = ownerKey(rawOwner);
        accounts.add(new Account(owner, displayName(owner, rawName, rawOwner), balance));
    }

    private static List<Account> unique(List<Account> accounts) throws UnclearException {
        Set<String> owners = new HashSet<>();
        for (Account account : accounts) {
            if (!owners.add(account.owner())) {
                throw new UnclearException("More than one balance belongs to " + account.name() + " (" + account.owner() + ")");
            }
        }
        return accounts;
    }

    // ── fines ────────────────────────────────────────────────────

    private List<Fine> fines(Collection<Account> accounts) throws SQLException, UnclearException {
        Map<String, String> names = new LinkedHashMap<>();
        accounts.forEach(account -> names.put(account.owner(), account.name()));
        List<Fine> result = new ArrayList<>();
        if (queries.fines().equalsIgnoreCase(NONE)) {
            notes.add("fines: none, as told by fines-query");
            return result;
        }
        if (!queries.fines().isEmpty()) {
            for (List<@Nullable Object> row : run(queries.fines())) {
                if (row.size() < 2) {
                    throw new UnclearException("fines-query must return the owner, the amount and optionally the reason and the issuer");
                }
                addFine(result, names, row.get(0), null, row.get(1), row.size() > 2 ? row.get(2) : null,
                        row.size() > 3 ? row.get(3) : null, null);
            }
            notes.add("fines: fines-query, " + result.size());
            return result;
        }
        List<Table> found = tables.values().stream().filter(t -> matches(FINES, t) && !matches(IGNORED, t)).toList();
        if (found.size() > 1) {
            throw new UnclearException("Several tables look like fines: " + String.join(", ", found.stream().map(Table::name).toList()));
        }
        if (found.isEmpty()) {
            String column = accountsTable == null ? null : accountsTable.column(FINE_COLUMNS);
            if (column == null) {
                throw new UnclearException("Fines were not found. If the old bank had none, set fines-query to \"" + NONE + "\"");
            }
            for (Map<String, @Nullable Object> row : accountsTable.rows()) {
                addFine(result, names, owner(accountsTable, row), name(accountsTable, row), row.get(column), null, null, null);
            }
            notes.add("fines: column " + accountsTable.name() + "." + column + ", " + result.size());
            return result;
        }
        Table table = found.getFirst();
        String amount = table.column(FINE_AMOUNTS);
        if (amount == null || table.column(IDS) == null && table.column(NAMES) == null) {
            throw new UnclearException("The columns of the table " + table.name() + " were not recognised");
        }
        String paid = table.column(PAID);
        String active = table.column(List.of("active", "is_active"));
        for (Map<String, @Nullable Object> row : table.rows()) {
            if (paid != null && isPaid(row.get(paid), table.name() + "." + paid)
                    || active != null && !isPaid(row.get(active), table.name() + "." + active)) {
                continue;
            }
            addFine(result, names, owner(table, row), name(table, row), row.get(amount), value(table, row, REASONS),
                    value(table, row, ISSUERS), value(table, row, DATES));
        }
        notes.add("fines: table " + table.name() + ", " + result.size() + " unpaid of " + table.rows().size()
                + (paid == null && active == null ? " (no column says which are paid, so all of them)" : ""));
        return result;
    }

    private static void addFine(List<Fine> fines, Map<String, String> names, @Nullable Object rawOwner, @Nullable Object rawName,
                                @Nullable Object rawAmount, @Nullable Object reason, @Nullable Object issuer,
                                @Nullable Object created) throws UnclearException {
        long amount = number(rawAmount, "fine of " + rawOwner);
        if (amount == 0) {
            return;
        }
        String owner = ownerKey(rawOwner);
        long time = created instanceof Number n ? n.longValue() : 0L;
        if (time > 0 && time < 100_000_000_000L) {
            time *= 1000L; // seconds
        }
        fines.add(new Fine(owner, names.getOrDefault(owner, displayName(owner, rawName, rawOwner)), amount,
                reason == null ? "" : String.valueOf(reason), issuer == null ? "" : String.valueOf(issuer),
                time > 0 ? time : System.currentTimeMillis()));
    }

    private static boolean isPaid(@Nullable Object value, String where) throws UnclearException {
        if (value == null) {
            return false;
        }
        if (value instanceof Number number) {
            return number.longValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty() || UNPAID_WORDS.contains(text)) {
            return false;
        }
        if (PAID_WORDS.contains(text)) {
            return true;
        }
        throw new UnclearException("The value \"" + value + "\" in " + where + " is unknown: is that fine paid?");
    }

    // ── treasury ─────────────────────────────────────────────────

    private long treasury() throws SQLException, UnclearException {
        if (queries.treasury().equalsIgnoreCase(NONE)) {
            notes.add("treasury: none, as told by treasury-query");
            return Math.max(0L, treasuryAccount);
        }
        if (!queries.treasury().isEmpty()) {
            List<List<@Nullable Object>> rows = run(queries.treasury());
            if (rows.size() != 1 || rows.getFirst().isEmpty()) {
                throw new UnclearException("treasury-query must return one number");
            }
            notes.add("treasury: treasury-query");
            return number(rows.getFirst().getFirst(), "treasury");
        }
        List<Long> found = new ArrayList<>();
        if (treasuryAccount >= 0) {
            notes.add("treasury: a row among the accounts");
            found.add(treasuryAccount);
        }
        for (Table table : tables.values()) {
            String key = table.column(List.of("key", "name", "id"));
            String keyed = table.column(List.of("value", "balance", "amount"));
            if (matches(TREASURY, table) && !matches(IGNORED, table)) {
                String column = table.column(BALANCES);
                if (column == null || table.rows().size() > 1) {
                    throw new UnclearException("The table " + table.name() + " does not hold one number");
                }
                found.add(table.rows().isEmpty() ? 0L : number(table.rows().getFirst().get(column), "treasury"));
                notes.add("treasury: table " + table.name() + "." + column);
            } else if (key != null && keyed != null && table != accountsTable) {
                for (Map<String, @Nullable Object> row : table.rows()) {
                    if (TREASURY.matcher(String.valueOf(row.get(key)).toLowerCase(Locale.ROOT)).matches()) {
                        found.add(number(row.get(keyed), "treasury"));
                        notes.add("treasury: table " + table.name() + ", key " + row.get(key));
                    }
                }
            }
        }
        if (found.size() != 1) {
            throw new UnclearException(found.isEmpty()
                    ? "The treasury was not found. If the old bank had none, set treasury-query to \"" + NONE + "\""
                    : "Several values look like the treasury: " + found);
        }
        return found.getFirst();
    }

    // ── values ───────────────────────────────────────────────────

    /** The UUID column wins over the nick; a numeric row id identifies nobody. */
    private static @Nullable Object owner(Table table, Map<String, @Nullable Object> row) throws UnclearException {
        for (String column : IDS) {
            Object value = row.get(column);
            if (value instanceof byte[] || value instanceof String) {
                return value;
            }
        }
        Object name = name(table, row);
        if (name == null) {
            throw new UnclearException("A row of " + table.name() + " has no owner: " + row);
        }
        return name;
    }

    private static @Nullable Object name(Table table, Map<String, @Nullable Object> row) {
        for (String column : NAMES) {
            if (table.columns().contains(column) && row.get(column) instanceof String text && !text.isBlank() && uuid(text) == null) {
                return text;
            }
        }
        return null;
    }

    private static @Nullable Object value(Table table, Map<String, @Nullable Object> row, List<String> names) {
        String column = table.column(names);
        return column == null ? null : row.get(column);
    }

    private static String ownerKey(@Nullable Object raw) throws UnclearException {
        if (raw instanceof byte[] bytes && bytes.length == 16) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            return new UUID(buffer.getLong(), buffer.getLong()).toString();
        }
        String text = String.valueOf(raw).trim();
        String uuid = uuid(text);
        if (uuid != null) {
            return uuid;
        }
        if (raw instanceof String && NICK.matcher(text).matches()) {
            return BankStorage.nameOwner(text);
        }
        throw new UnclearException("\"" + text + "\" is neither a UUID nor a nick");
    }

    private static @Nullable String uuid(String text) {
        String hex = text.replace("-", "");
        if (hex.length() != 32 || !hex.matches("[0-9a-fA-F]{32}")) {
            return null;
        }
        return hex.toLowerCase(Locale.ROOT).replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5");
    }

    private static String displayName(String owner, @Nullable Object rawName, @Nullable Object rawOwner) {
        if (rawName instanceof String name && !name.isBlank()) {
            return name.trim();
        }
        return owner.startsWith("name:") ? String.valueOf(rawOwner).trim() : owner;
    }

    private static long number(@Nullable Object value, String what) throws UnclearException {
        try {
            double number = value == null ? 0 : value instanceof Number n ? n.doubleValue() : Double.parseDouble(String.valueOf(value).trim());
            if (number >= 0 && number <= 1e12 && number == Math.rint(number)) {
                return (long) number;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        throw new UnclearException("Not a whole non-negative number: " + what + " = " + value);
    }

    private static boolean matches(Pattern pattern, Table table) {
        return pattern.matcher(table.name().toLowerCase(Locale.ROOT)).matches();
    }

    // ── file ─────────────────────────────────────────────────────

    private void loadTables() throws SQLException {
        List<String> names = new ArrayList<>();
        for (List<@Nullable Object> row : run("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")) {
            names.add(String.valueOf(row.getFirst()));
        }
        for (String name : names) {
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT * FROM \"" + name.replace("\"", "\"\"") + "\"")) {
                ResultSetMetaData meta = rows.getMetaData();
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    columns.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
                }
                List<Map<String, @Nullable Object>> content = new ArrayList<>();
                while (rows.next()) {
                    Map<String, @Nullable Object> row = new LinkedHashMap<>();
                    for (int i = 0; i < columns.size(); i++) {
                        row.put(columns.get(i), rows.getObject(i + 1));
                    }
                    content.add(row);
                }
                tables.put(name, new Table(name, columns, content));
            }
        }
    }

    private List<List<@Nullable Object>> run(String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            List<List<@Nullable Object>> result = new ArrayList<>();
            while (rows.next()) {
                List<@Nullable Object> row = new ArrayList<>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) {
                    row.add(rows.getObject(i));
                }
                result.add(row);
            }
            return result;
        }
    }

    private String layout() {
        StringBuilder text = new StringBuilder("Tables of the old bank:");
        for (Table table : tables.values()) {
            text.append("\n  ").append(table.name()).append(" (").append(String.join(", ", table.columns())).append("), rows: ")
                    .append(table.rows().size());
        }
        return text.toString();
    }
}
