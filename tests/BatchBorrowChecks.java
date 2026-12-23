import library.Book;
import library.Library;
import library.Loan;
import library.Member;
import library.XmlLibraryStorage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class BatchBorrowChecks {
    private static int checks;

    private static void check(boolean result, String message) {
        checks++;
        if (!result) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC);
        Library library = new Library(10, 2, clock);
        Member member = new Member("Batch", "Reader");
        library.addMember(member);
        Book a = new Book("A", "Author"), b = new Book("B", "Author");
        Book c = new Book("C", "Author"), d = new Book("D", "Author");
        for (Book book : List.of(a, b, c, d)) library.addItem(book);
        int id = member.getMemberID();
        check(library.getRemainingLoanSlots(id) == 3, "Initially three slots");
        check(library.getRemainingLoanSlots(-1) == 0, "Missing member has no slots");
        check(!library.tryBorrowItems(id, null), "Null list rejected");
        check(!library.tryBorrowItems(id, List.of()), "Empty list rejected");
        check(!library.tryBorrowItems(-1, List.of(a.getItemID())), "Missing member rejected");
        check(!library.tryBorrowItems(id, Arrays.asList(a.getItemID(), null)), "Null ID rejected");
        check(!library.tryBorrowItems(id, List.of(a.getItemID(), a.getItemID())), "Duplicate rejected");
        check(!library.tryBorrowItems(id, List.of(a.getItemID(), -1)), "Missing item rejected");
        check(library.getLoanHistory().isEmpty() && a.isAvailable(), "No partial mutation");
        check(library.tryBorrowItem(id, a.getItemID()), "Existing active loan");
        check(!library.tryBorrowItems(id, List.of(b.getItemID(), c.getItemID(), d.getItemID())), "Existing active counts toward cap");
        check(library.tryBorrowItems(id, List.of(b.getItemID(), c.getItemID())), "Two-item batch succeeds");
        List<Loan> history = library.getLoanHistory();
        check(history.size() == 3 && history.get(2).getLoanID() == 3, "Failed requests do not consume IDs");
        check(history.get(1).getBorrowedAt().equals(history.get(2).getBorrowedAt()), "Batch timestamp shared");
        check(library.getRemainingLoanSlots(id) == 0, "Limit reached");
        check(!library.tryBorrowItem(id, d.getItemID()), "Single-item API enforces cap");
        check(library.tryReturnItem(id, a.getItemID()), "Return succeeds");
        check(library.getRemainingLoanSlots(id) == 1, "Return restores one slot");
        check(library.tryBorrowItems(id, List.of(d.getItemID())), "One-item selection uses restored slot");
        check(library.getLoanHistory().get(3).getLoanID() == 4, "No gaps after cap rejection");
        Path saved = Files.createTempFile("librix-batch-", ".xml");
        Files.delete(saved);
        try {
            XmlLibraryStorage.save(library, saved);
            Library loaded = XmlLibraryStorage.load(saved, clock);
            check(loaded.getRemainingLoanSlots(id) == 0, "Loaded active loans count");
            check(!loaded.tryBorrowItems(id, List.of(a.getItemID())), "Reload cannot bypass cap");
        } finally {
            Files.deleteIfExists(saved);
        }
        Library rollback = new Library(2, 1, clock);
        Member other = new Member("Rollback", "Reader");
        rollback.addMember(other);
        Book good = new Book("Good", "Author");
        Book failing = new Book("Failing", "Author") {
            @Override public void borrowItem(int itemID) {
                super.borrowItem(itemID);
                throw new IllegalStateException("Injected transition failure");
            }
        };
        rollback.addItem(good);
        rollback.addItem(failing);
        check(!rollback.tryBorrowItems(other.getMemberID(), List.of(good.getItemID(), failing.getItemID())), "Transition failure rejects batch");
        check(good.isAvailable() && failing.isAvailable() && rollback.getLoanHistory().isEmpty(), "Transition failure rolls back all state");
        check(rollback.tryBorrowItem(other.getMemberID(), good.getItemID()), "Context cleared after rollback");
        check(rollback.getLoanHistory().get(0).getLoanID() == 1, "Rollback consumes no IDs");
        System.out.println("PASS: " + checks + " batch borrowing checks");
    }
}
