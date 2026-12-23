import library.*;
import java.nio.file.*;
import java.util.List;

public class DesktopBackendChecks {
    private static int count;

    private static void check(boolean value, String details) {
        if (!value) throw new AssertionError(details);
        count++;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        Library library = new Library(2, 2);
        Book book = new Book("Title", "Author");
        Member member = new Member("First", "Last");
        Magazine magazine = new Magazine("Weekly", "2026");
        check(library.tryAddItem(book) && library.tryAddItem(magazine), "Structured item registration");
        check(library.tryAddMember(member) && !library.tryAddMember(member), "Structured member registration");
        check(!library.tryAddItem(new Book("Overflow", "Author")), "Capacity failure reported");
        check(library.getItems().equals(List.of(book, magazine)) && library.getMembers().equals(List.of(member)),
                "Snapshots contain only occupied entries");
        try {
            library.getItems().clear();
            throw new AssertionError("Item snapshot is mutable");
        } catch (UnsupportedOperationException expected) { count++; }
        try {
            library.getMembers().clear();
            throw new AssertionError("Member snapshot is mutable");
        } catch (UnsupportedOperationException expected) { count++; }
        check(book.getTitle().equals("Title") && member.getFirstName().equals("First")
                && member.getLastName().equals("Last"), "Fields available without parsing presentation text");
        check(book.getCategory().isEmpty(), "New books have no category");
        check(library.setBookCategory(book.getItemID(), "Science & engineering"), "Book categorization");
        check(!library.setBookCategory(magazine.getItemID(), "Science") && !library.setBookCategory(book.getItemID(), null),
                "Invalid category changes refused");
        check(library.tryBorrowItem(member.getMemberID(), book.getItemID())
                && !library.tryBorrowItem(member.getMemberID(), book.getItemID()), "Borrow success and failure results");
        check(!library.tryReturnItem(-1, book.getItemID())
                && library.tryReturnItem(member.getMemberID(), book.getItemID()), "Return success and failure results");
        Path file = dir.resolve("catalog.xml");
        XmlLibraryStorage.save(library, file);
        check(((Book) XmlLibraryStorage.load(file).searchItemByID(book.getItemID())).getCategory()
                .equals("Science & engineering"), "Category survives XML reload");
        Path older = dir.resolve("older.xml");
        String v4 = Files.readString(file).replace("version=\"6\"", "version=\"4\"")
                .replaceAll("<category>[^<]*</category>", "").replace(" rating=\"0\"", "");
        Files.writeString(older, v4);
        check(((Book) XmlLibraryStorage.load(older).searchItemByID(book.getItemID())).getCategory().isEmpty(),
                "V1.1 data loads with an empty category");
        check(library.setBookCategory(book.getItemID(), "") && book.getCategory().isEmpty(), "Category can be cleared");
        System.out.println("PASS: " + count + " desktop backend checks");
    }
}

