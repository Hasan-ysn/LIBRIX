import library.*;
import java.nio.file.*;
import java.time.*;
import java.io.IOException;

public class MaintenanceChecks {
    private static int count;

    private static void check(boolean result, String label) {
        count++;
        if (!result) throw new AssertionError(label);
    }

    public static void main(String[] args) throws IOException {
        Path folder = Files.createDirectories(Path.of(args[0]));
        Path file = folder.resolve("maintenance.xml");
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
        Library library = new Library(3, 2, clock);
        Member reader = new Member("Original", "Reader");
        Member other = new Member("Other", "Reader");
        Book book = new Book("Original title", "Original author");
        Magazine magazine = new Magazine("Archive", "2026");
        LibraryItem reference = new LibraryItem("Reference");
        int memberId = reader.getMemberID();
        int itemId = book.getItemID();
        library.addMember(reader);
        library.addMember(other);
        library.addItem(book);
        library.addItem(magazine);
        library.addItem(reference);
        library.borrowItem(memberId, itemId);
        check(!library.deleteMember(memberId), "Active borrower cannot be deleted");
        check(!library.deleteItem(itemId), "Borrowed item cannot be deleted");
        check(library.editMember(memberId, "New", "Reader"), "Edit active borrower");
        check(library.editBook(itemId, "New title", "New author"), "Edit borrowed book");
        check(library.editMagazine(magazine.getItemID(), "Updated archive", "2027"), "Edit magazine");
        check(!library.editBook(magazine.getItemID(), "Wrong type", "Author"), "Reject wrong item type");
        check(!library.editMagazine(-1, "Missing", "2027"), "Reject missing item");
        check(!library.editMember(memberId, "   ", "Reader"), "Reject blank name");
        check(!library.editBook(itemId, "Another title", "Bad\u0001author"), "Reject illegal XML character");
        check(book.getAuthor().equals("New author") && book.toString().contains("New title"), "Invalid edit leaves all fields intact");
        check(library.searchItemByID(itemId) == book && !book.isAvailable(), "Edit preserves object, ID and availability");
        check(library.findMemberByID(memberId) == reader && reader.getName().equals("New Reader"), "Member retains object and ID");
        check(library.getActiveLoan(itemId).getItemTitleSnapshot().equals("Original title"), "Book edit preserves loan snapshot");
        check(library.getActiveLoan(itemId).getMemberNameSnapshot().equals("Original Reader"), "Member edit preserves loan snapshot");

        XmlLibraryStorage.save(library, file);
        String schema5 = Files.readString(file);
        Path legacy = folder.resolve("schema3.xml");
        Files.writeString(legacy, schema5.replace("version=\"6\"", "version=\"3\"").replace("<category/>", "").replace(" rating=\"0\"", ""));
        check(XmlLibraryStorage.load(legacy, clock).getActiveLoan(itemId).hasDeadline(), "Schema 3 with an active loan still loads");
        Library restored = XmlLibraryStorage.load(file, clock);
        check(restored.findMemberByID(memberId).getName().equals("New Reader"), "Edited member survives reload");
        check(((Magazine) restored.searchItemByID(magazine.getItemID())).getIssueDate().equals("2027"), "Magazine edit survives reload");
        check(!restored.deleteMember(memberId) && !restored.deleteItem(itemId), "Restored active loans still block deletions");
        library.returnItem(memberId, itemId);
        check(library.deleteMember(memberId) && library.deleteItem(itemId), "Completed loan allows both deletions");
        check(!library.deleteMember(memberId) && !library.deleteItem(itemId), "Repeat deletion returns false");
        check(library.findMemberByID(memberId) == null && library.searchItemByID(itemId) == null, "Deleted records absent");
        check(library.findMemberByID(other.getMemberID()) == other
                && library.searchItemByID(magazine.getItemID()) == magazine
                && library.searchItemByID(reference.getItemID()) == reference, "Compaction preserves other records");
        library.addMember(reader);
        library.addItem(book);
        check(library.findMemberByID(memberId) == null && library.searchItemByID(itemId) == null, "Deleted records cannot be re-registered");
        Member replacement = new Member("Replacement", "Reader");
        Book replacementBook = new Book("Replacement title", "Author");
        library.addMember(replacement);
        library.addItem(replacementBook);
        check(replacement.getMemberID() > memberId && replacementBook.getItemID() > itemId, "IDs are not reused");
        check(library.findMemberByID(replacement.getMemberID()) == replacement
                && library.searchItemByID(replacementBook.getItemID()) == replacementBook, "Both slots reusable");
        XmlLibraryStorage.save(library, file);
        restored = XmlLibraryStorage.load(file, clock);
        check(restored.findMemberByID(memberId) == null && restored.searchItemByID(itemId) == null, "Reload preserves deletion");
        Loan history = restored.getLoanHistory().get(0);
        check(!history.isActive() && history.getMemberID() == memberId && history.getItemID() == itemId
                && history.getMemberNameSnapshot().equals("Original Reader")
                && history.getItemTitleSnapshot().equals("Original title") && history.hasDeadline(),
                "Completed history persists with both catalog references deleted");
        check(restored.getActiveLoan(itemId) == null, "Archived record is not active");
        // The loaded snapshot must guard retired identities even when a slot is free.
        check(restored.deleteMember(replacement.getMemberID()), "Free a slot in the restored catalog");
        restored.addMember(reader);
        check(restored.findMemberByID(memberId) == null, "Historical deleted ID cannot re-register after reload");
        Files.writeString(legacy, Files.readString(file).replace("version=\"6\"", "version=\"3\"").replace("<category/>", "").replace(" rating=\"0\"", ""));
        try {
            XmlLibraryStorage.load(legacy, clock);
            throw new AssertionError("Schema 3 accepted missing historical references");
        } catch (IOException expected) {
            check(expected.getMessage().contains("missing member or item"), "Schema 3 retains historical reference validation");
        }
        check(XmlLibraryStorage.load(folder.resolve("maintenance.xml.bak"), clock).getActiveLoan(itemId) != null,
                "Previous active snapshot stays recoverable");
        System.out.println("PASS: " + count + " maintenance checks");
    }
}

