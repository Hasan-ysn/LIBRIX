import library.*;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Run in a fresh JVM so ID sequences start at their specified initial values. */
public class Phase1Checks {
    private static int checks;
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    private static Object field(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        check(Modifier.isPrivate(field.getModifiers()), name + " must be private");
        field.setAccessible(true);
        return field.get(target);
    }
    public static void main(String[] args) throws Exception {
        Member empty = new Member();
        Member hasan = new Member("Hasan", "Yassin");
        check(empty.getMemberID() == 1 && hasan.getMemberID() == 2, "Sequential member IDs");
        check(((String)field(empty, "firstName")).isEmpty(), "Default first name");
        check(((String)field(empty, "lastName")).isEmpty(), "Default last name");
        hasan.setName("Ali", "Hassan");
        check(hasan.getName().equals("Ali Hassan"), "Name update");
        check(hasan.getMemberID() == 2, "Rename preserves identity");
        check(hasan.toString().contains("Ali Hassan") && hasan.toString().contains("2"), "Member description");

        LibraryItem plain = new LibraryItem();
        Book book = new Book("Java Basics", "Author A");
        Magazine magazine = new Magazine("Science", "December 2026");
        Book emptyBook = new Book();
        Magazine emptyMagazine = new Magazine();
        LibraryItem named = new LibraryItem("Reference");
        LibraryItem[] items = {plain, book, magazine, emptyBook, emptyMagazine, named};
        for (int i = 0; i < items.length; i++) {
            check(items[i].getItemID() == i + 1, "Shared item sequence across subclasses");
            check(items[i].isAvailable(), "New items available");
            check(items[i] instanceof Transaction, "Inherited transaction contract");
        }
        check(!Modifier.isAbstract(LibraryItem.class.getModifiers()), "LibraryItem remains concrete");
        check(((String)field(plain, "title")).isEmpty(), "Default title");
        check(emptyBook.getAuthor().isEmpty() && emptyMagazine.getIssueDate().isEmpty(), "Subclass defaults");
        check(book.getAuthor().equals("Author A"), "Parameterized author");
        check(magazine.getIssueDate().equals("December 2026"), "Parameterized issue date");
        check(items[1].toString().contains("Java Basics") && items[1].toString().contains("Author A"), "Book polymorphic description");
        check(items[2].toString().contains("Science") && items[2].toString().contains("December 2026"), "Magazine polymorphic description");
        check(new Member().getMemberID() == 3, "Item creation does not consume member IDs");

        Library library = new Library(3, 2);
        check(((LibraryItem[])field(library, "items")).length == 3, "Item capacity");
        check(((Member[])field(library, "members")).length == 2, "Member capacity");
        check((int)field(library, "itemCount") == 0 && (int)field(library, "memberCount") == 0, "Initial counts");
        new Library(0, 0);
        for (int[] capacity : new int[][] {{-1, 1}, {1, -1}}) {
            try {
                new Library(capacity[0], capacity[1]);
                throw new AssertionError("Negative capacity accepted");
            } catch (IllegalArgumentException expected) {
                check(true, "Negative capacity rejected");
            }
        }
        System.out.println("PASS: " + checks + " Phase 1 checks");
    }
}

