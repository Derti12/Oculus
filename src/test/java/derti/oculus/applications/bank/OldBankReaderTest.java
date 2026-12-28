package derti.oculus.applications.bank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.bank.OldBankReader.Data;
import derti.oculus.applications.bank.OldBankReader.Queries;
import derti.oculus.applications.bank.OldBankReader.UnclearException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The layout of the old bank is unknown, so several likely ones are tried. */
class OldBankReaderTest {

    private static final Queries GUESS = new Queries("", "", "");
    private static final String A = "11111111-2222-3333-4444-555555555555";
    private static final String B = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

    @TempDir
    Path folder;

    private Data read(Queries queries, String... statements) throws Exception {
        Path file = Files.createTempFile(folder, "old", ".db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
        return OldBankReader.read(file, queries);
    }

    @Test
    void separateTables() throws Exception {
        Data data = read(GUESS,
                "CREATE TABLE accounts(uuid TEXT PRIMARY KEY, name TEXT, balance INTEGER)",
                "INSERT INTO accounts VALUES ('" + A + "', 'Anna', 120), ('" + B + "', 'Boris', 0)",
                "CREATE TABLE fines(id INTEGER PRIMARY KEY, player_uuid TEXT, amount INTEGER, reason TEXT, issued_by TEXT, paid INTEGER, created_at INTEGER)",
                "INSERT INTO fines VALUES (1, '" + B + "', 15, 'спам', 'Admin', 0, 1700000000), (2, '" + A + "', 9, '', 'Admin', 1, 1700000000)",
                "CREATE TABLE treasury(id INTEGER PRIMARY KEY, balance INTEGER)",
                "INSERT INTO treasury VALUES (1, 777)",
                "CREATE TABLE transactions(id INTEGER, uuid TEXT, amount INTEGER)",
                "INSERT INTO transactions VALUES (1, '" + A + "', 5)");
        assertEquals(2, data.accounts().size());
        assertEquals(new OldBankReader.Account(A, "Anna", 120), data.accounts().getFirst());
        assertEquals(1, data.fines().size());
        assertEquals("Boris", data.fines().getFirst().name());
        assertEquals("спам", data.fines().getFirst().reason());
        assertEquals("Admin", data.fines().getFirst().issuer());
        assertEquals(1_700_000_000_000L, data.fines().getFirst().created());
        assertEquals(777, data.treasury());
    }

    @Test
    void everythingInOneTable() throws Exception {
        Data data = read(GUESS,
                "CREATE TABLE players(uuid TEXT, balance INTEGER, fine INTEGER)",
                "INSERT INTO players VALUES ('" + A + "', 5, 3), ('" + B + "', 6, 0), ('treasury', 42, 0)");
        assertEquals(2, data.accounts().size());
        assertEquals(3, data.fines().getFirst().amount());
        assertEquals(1, data.fines().size());
        assertEquals(42, data.treasury());
    }

    @Test
    void nicksAndKeyValueTreasury() throws Exception {
        Data data = read(GUESS,
                "CREATE TABLE bank_accounts(player TEXT, money REAL)",
                "INSERT INTO bank_accounts VALUES ('Anna', 12.0), ('Boris_2', 3.0)",
                "CREATE TABLE player_fines(player TEXT, amount REAL, status TEXT)",
                "INSERT INTO player_fines VALUES ('Anna', 2.0, 'unpaid'), ('Anna', 4.0, 'paid')",
                "CREATE TABLE meta(key TEXT, value TEXT)",
                "INSERT INTO meta VALUES ('kazna_balance', '90'), ('schema', '3')");
        assertEquals("name:anna", data.accounts().getFirst().owner());
        assertEquals("Anna", data.accounts().getFirst().name());
        assertEquals(12, data.accounts().getFirst().balance());
        assertEquals(1, data.fines().size());
        assertEquals(90, data.treasury());
    }

    @Test
    void uuidsWithoutDashesAndInBinary() throws Exception {
        Data data = read(new Queries("", "none", "none"),
                "CREATE TABLE balances(player_uuid, balance INTEGER)",
                "INSERT INTO balances VALUES ('" + A.replace("-", "") + "', 1), (x'" + B.replace("-", "") + "', 2)");
        assertEquals(A, data.accounts().get(0).owner());
        assertEquals(B, data.accounts().get(1).owner());
        assertEquals(0, data.treasury());
    }

    @Test
    void queriesReplaceTheGuess() throws Exception {
        Data data = read(new Queries("SELECT who, nick, cash / 9 FROM t1", "SELECT who, owed FROM t2", "SELECT 5"),
                "CREATE TABLE t1(who TEXT, nick TEXT, cash INTEGER)",
                "INSERT INTO t1 VALUES ('" + A + "', 'Anna', 90)",
                "CREATE TABLE t2(who TEXT, owed INTEGER)",
                "INSERT INTO t2 VALUES ('" + A + "', 8)");
        assertEquals(10, data.accounts().getFirst().balance());
        assertEquals(8, data.fines().getFirst().amount());
        assertEquals(5, data.treasury());
    }

    /** Nothing may be lost silently: anything doubtful stops the import and shows the tables. */
    @Test
    void doubtfulDataIsRefused() throws Exception {
        String accounts = "CREATE TABLE accounts(uuid TEXT, balance)";
        String[][] cases = {
                {"CREATE TABLE stuff(a TEXT, b INTEGER)"},
                {accounts, "INSERT INTO accounts VALUES ('" + A + "', 5)"}, // no fines, no treasury
                {accounts, "INSERT INTO accounts VALUES ('" + A + "', -5)"},
                {accounts, "INSERT INTO accounts VALUES ('" + A + "', 1.5)"},
                {accounts, "INSERT INTO accounts VALUES ('" + A + "', 5), ('" + A + "', 6)"},
                {accounts, "INSERT INTO accounts VALUES ('" + A + "', 5)", "CREATE TABLE treasury(balance INTEGER)",
                        "CREATE TABLE fines(uuid TEXT, amount INTEGER, status TEXT)",
                        "INSERT INTO fines VALUES ('" + A + "', 5, 'maybe')"}};
        for (String[] statements : cases) {
            UnclearException error = assertThrows(UnclearException.class, () -> read(GUESS, statements), String.join("; ", statements));
            assertTrue(error.getMessage().contains("Tables of the old bank:"), error.getMessage());
        }
    }
}
