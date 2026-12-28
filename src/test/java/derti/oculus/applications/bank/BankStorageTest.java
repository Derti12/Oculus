package derti.oculus.applications.bank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.bank.BankStorage.Change;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BankStorageTest {

    private static final String ANNA = new UUID(1, 1).toString();
    private static final String BORIS = new UUID(2, 2).toString();

    @TempDir
    Path folder;
    private BankStorage bank;

    @BeforeEach
    void open() {
        bank = BankStorage.open(folder.resolve("bank.db"));
    }

    @AfterEach
    void close() {
        bank.close();
    }

    private static Change change(String owner, long delta, String kind) {
        return new Change(owner, owner.equals(ANNA) ? "Anna" : owner.equals(BORIS) ? "Boris" : "Казна", delta, kind, "");
    }

    @Test
    void transferMovesEverythingOrNothing() {
        assertTrue(bank.apply(change(ANNA, 10, "deposit")));
        assertTrue(bank.apply(change(ANNA, -4, "transfer-out"), change(BORIS, 4, "transfer-in")));
        assertEquals(6, bank.balance(ANNA));
        assertEquals(4, bank.balance(BORIS));

        assertFalse(bank.apply(change(ANNA, -7, "transfer-out"), change(BORIS, 7, "transfer-in")));
        assertEquals(6, bank.balance(ANNA));
        assertEquals(4, bank.balance(BORIS));
        assertEquals(List.of("transfer-out", "deposit"),
                bank.history(ANNA, 10).stream().map(BankStorage.Entry::kind).toList());
    }

    @Test
    void finesSurviveARestartAndGoToTheTreasury() {
        bank.apply(change(ANNA, 5, "deposit"));
        bank.addFine(ANNA, "Anna", 8, "грифинг", "Admin");
        bank.close();
        bank = BankStorage.open(folder.resolve("bank.db"));

        BankStorage.Fine fine = bank.fines(ANNA).getFirst();
        assertEquals("грифинг", fine.reason());
        assertFalse(bank.payFine(fine), "5 is not enough for 8");
        assertEquals(5, bank.balance(ANNA));
        assertEquals(1, bank.fines(ANNA).size());

        bank.apply(change(ANNA, 5, "deposit"));
        assertTrue(bank.payFine(fine));
        assertFalse(bank.payFine(fine), "a fine is paid once");
        assertEquals(2, bank.balance(ANNA));
        assertEquals(8, bank.balance(BankStorage.TREASURY));
        assertTrue(bank.fines(ANNA).isEmpty());
    }

    @Test
    void pardonedFineCannotBePaid() {
        bank.apply(change(ANNA, 5, "deposit"));
        bank.addFine(ANNA, "Anna", 3, "", "Admin");
        BankStorage.Fine fine = bank.fines(ANNA).getFirst();
        assertEquals(1, bank.allFines(10).size());
        assertTrue(bank.pardon(fine.id()));
        assertFalse(bank.payFine(fine));
        assertEquals(5, bank.balance(ANNA));
    }

    @Test
    void invoiceIsPaidOnce() {
        bank.apply(change(BORIS, 9, "deposit"));
        int id = bank.addInvoice(ANNA, "Anna", BORIS, "Boris", 6);
        assertEquals(1, bank.invoices(ANNA).size());
        BankStorage.Invoice invoice = bank.invoice(id).orElseThrow();
        assertEquals("Boris", invoice.payerName());
        assertTrue(bank.payInvoice(invoice));
        assertFalse(bank.payInvoice(invoice));
        assertFalse(bank.closeInvoice(id));
        assertEquals(6, bank.balance(ANNA));
        assertEquals(3, bank.balance(BORIS));
        assertTrue(bank.invoices(BORIS).isEmpty());
    }

    @Test
    void donorsAreSortedByTheirSum() {
        for (String owner : List.of(ANNA, BORIS)) {
            bank.apply(change(owner, 50, "deposit"));
        }
        bank.apply(change(ANNA, -3, "donate"), change(BankStorage.TREASURY, 3, "donation"));
        bank.apply(change(BORIS, -5, "donate"), change(BankStorage.TREASURY, 5, "donation"));
        bank.apply(change(ANNA, -4, "donate"), change(BankStorage.TREASURY, 4, "donation"));
        assertEquals(List.of("Anna", "Boris"), bank.donors(10).stream().map(BankStorage.Donor::name).toList());
        assertEquals(7, bank.donors(10).getFirst().amount());
        assertEquals(12, bank.balance(BankStorage.TREASURY));
    }

    @Test
    void failureInTheMiddleRollsBack() {
        bank.apply(change(ANNA, 10, "deposit"));
        // The second change breaks a NOT NULL constraint after the first one has been written.
        assertThrows(BankStorage.BankException.class, () -> bank.apply(change(ANNA, -4, "transfer-out"),
                new Change(BORIS, "Boris", 4, null, "")));
        assertEquals(10, bank.balance(ANNA));
        assertEquals(0, bank.balance(BORIS));
        assertTrue(bank.apply(change(ANNA, -1, "withdraw")), "the bank keeps working afterwards");
    }

    @Test
    void importAddsToWhatIsThereAndHappensOnce() {
        bank.apply(change(ANNA, 1, "deposit"));
        OldBankReader.Data old = new OldBankReader.Data(
                List.of(new OldBankReader.Account(ANNA, "Anna", 100),
                        new OldBankReader.Account(BankStorage.nameOwner("Boris"), "Boris", 40)),
                List.of(new OldBankReader.Fine(BankStorage.nameOwner("Boris"), "Boris", 7, "", "", 1L)), 55, List.of());
        assertNull(bank.imported());
        bank.importOld(old, "old.db");
        assertNotNull(bank.imported());
        assertThrows(IllegalStateException.class, () -> bank.importOld(old, "old.db"));
        assertEquals(101, bank.balance(ANNA));
        assertEquals(55, bank.balance(BankStorage.TREASURY));
        assertEquals(40, bank.findByName("BORIS").orElseThrow().balance());

        // Boris was known by nick only and joins for the first time.
        bank.joined(BORIS, "Boris");
        assertEquals(40, bank.balance(BORIS));
        assertEquals(7, bank.fines(BORIS).getFirst().amount());
        assertEquals(0, bank.balance(BankStorage.nameOwner("Boris")));
        bank.joined(BORIS, "Boris");
        assertEquals(40, bank.balance(BORIS), "the second join adds nothing");
        assertTrue(Files.exists(folder.resolve("bank.db")));
    }

    @Test
    void amountsAreReadStrictly() {
        assertEquals(12, BankManager.parseAmount("12", 100).orElseThrow());
        assertEquals(1200, BankManager.parseAmount("1 200 АР", 5000).orElseThrow());
        for (String bad : List.of("0", "-5", "101", "1.5", "abc", "", "99999999999")) {
            assertTrue(BankManager.parseAmount(bad, 100).isEmpty(), bad);
        }
        assertEquals("12 480 АР", BankManager.format(12480));
        assertEquals("-7 АР", BankManager.format(-7));
    }
}
