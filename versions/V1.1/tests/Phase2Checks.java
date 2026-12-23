import library.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Public-behavior acceptance checks for the mandatory backend. */
public class Phase2Checks {
    private static int checks;
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    private static String output(Runnable action) {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            action.run();
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
    private static void feedback(Runnable action, String context) {
        check(!output(action).isBlank(), context + " needs feedback");
    }
    public static void main(String[] args) {
        Library library = new Library(2, 2);
        Member first = new Member("Hasan", "Yassin");
        Member second = new Member("Ali", "Hassan");
        Member extra = new Member("Extra", "Member");
        Book book = new Book("Java Basics", "Author A");
        Magazine magazine = new Magazine("Science", "December 2026");
        Book rejected = new Book("Overflow", "Author B");
        check(library.searchItemByID(book.getItemID()) == null, "Empty item search");
        check(library.findMemberByID(first.getMemberID()) == null, "Empty member search");
        feedback(library::printAllItems, "Empty catalog");
        feedback(() -> library.addItem(null), "Null item");
        feedback(() -> library.addMember(null), "Null member");
        feedback(() -> library.addItem(book), "Add book");
        feedback(() -> library.addMember(first), "Add member");
        feedback(() -> library.addItem(book), "Duplicate item");
        feedback(() -> library.addMember(first), "Duplicate member");
        feedback(() -> library.addItem(magazine), "Add magazine after duplicate rejection");
        feedback(() -> library.addMember(second), "Add second member after duplicate rejection");
        check(library.searchItemByID(book.getItemID()) == book, "Book found by identity");
        check(library.searchItemByID(magazine.getItemID()) == magazine, "Magazine found: rejection did not consume capacity");
        check(library.findMemberByID(first.getMemberID()) == first, "First member lookup");
        check(library.findMemberByID(second.getMemberID()) == second, "Second member: rejection did not consume capacity");
        check(output(() -> library.addItem(rejected)).contains("Library is full. Cannot add more items."), "Exact item capacity feedback");
        check(output(() -> library.addMember(extra)).contains("Library has reached maximum member capacity."), "Exact member capacity feedback");
        check(library.searchItemByID(rejected.getItemID()) == null, "Full capacity rejected item absent");
        check(library.findMemberByID(extra.getMemberID()) == null, "Full capacity rejected member absent");
        for (int id : new int[] {-1, 0, Integer.MAX_VALUE}) {
            check(library.searchItemByID(id) == null, "Invalid/missing item lookup");
            check(library.findMemberByID(id) == null, "Invalid/missing member lookup");
            feedback(() -> library.borrowItem(id, book.getItemID()), "Unknown borrower");
            feedback(() -> library.borrowItem(first.getMemberID(), id), "Unknown borrowed item");
            feedback(() -> library.returnItem(id, book.getItemID()), "Unknown returning member");
            feedback(() -> library.returnItem(first.getMemberID(), id), "Unknown returned item");
            check(book.isAvailable(), "Invalid operations preserve availability");
        }
        String listing = output(library::printAllItems);
        check(listing.contains("Library Items:"), "Catalog header");
        check(listing.contains(book.toString()) && listing.contains(magazine.toString()), "Polymorphic complete catalog");
        check(listing.indexOf(book.toString()) == listing.lastIndexOf(book.toString()), "No duplicate catalog row");
        check(output(() -> library.borrowItem(first.getMemberID(), book.getItemID())).contains("Item borrowed: Java Basics"), "Borrow feedback");
        check(!book.isAvailable() && magazine.isAvailable(), "Borrow affects only requested item");
        feedback(() -> library.borrowItem(second.getMemberID(), book.getItemID()), "Double borrow");
        check(!book.isAvailable(), "Double borrow remains unavailable");
        feedback(() -> library.returnItem(extra.getMemberID(), book.getItemID()), "Unregistered return");
        check(!book.isAvailable(), "Invalid return preserves borrowed state");
        check(output(() -> library.returnItem(first.getMemberID(), book.getItemID())).contains("Item returned: Java Basics"), "Return feedback");
        check(book.isAvailable(), "Return restores availability");
        feedback(() -> library.returnItem(first.getMemberID(), book.getItemID()), "Return available item");
        check(book.isAvailable(), "Repeated return stays available");
        Magazine standalone = new Magazine("Standalone", "2026");
        Transaction transaction = standalone;
        feedback(() -> transaction.borrowItem(book.getItemID()), "Wrong item ID on transaction");
        check(standalone.isAvailable(), "Wrong ID borrow preserves state");
        feedback(() -> transaction.borrowItem(standalone.getItemID()), "Interface borrow");
        check(!standalone.isAvailable(), "Interface borrow changes state");
        feedback(() -> transaction.returnItem(book.getItemID()), "Wrong return ID");
        check(!standalone.isAvailable(), "Wrong ID return preserves borrowed state");
        feedback(() -> transaction.returnItem(standalone.getItemID()), "Interface return");
        check(standalone.isAvailable(), "Interface return changes state");
        Library zero = new Library(0, 0);
        check(output(() -> zero.addItem(new Book("Zero", "Author"))).contains("Library is full. Cannot add more items."), "Zero item capacity");
        check(output(() -> zero.addMember(first)).contains("Library has reached maximum member capacity."), "Zero member capacity");
        check(zero.searchItemByID(book.getItemID()) == null && zero.findMemberByID(first.getMemberID()) == null, "Zero capacity stores nothing");
        Library partial = new Library(4, 4);
        output(() -> partial.addItem(new Book("Partial", "Author")));
        output(() -> partial.addMember(first));
        check(partial.searchItemByID(magazine.getItemID()) == null, "Partially filled item array handles null slots");
        check(partial.findMemberByID(second.getMemberID()) == null, "Partially filled member array handles null slots");
        System.out.println("PASS: " + checks + " Phase 2 checks");
    }
}

