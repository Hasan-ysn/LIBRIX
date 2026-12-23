import library.*;
import java.time.*;
import java.nio.file.*;

public class RatingChecks {
    static int checks;
    static void check(boolean condition, String message) {
        checks++; if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Library lib = new Library(3, 2, Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC));
        Member a = new Member("A", "Reader"), b = new Member("B", "Reader");
        lib.addMember(a); lib.addMember(b);
        Book book = new Book("Rated", "Author"); Magazine magazine = new Magazine("Magazine", "2026");
        lib.addItem(book); lib.addItem(magazine);
        check(lib.tryBorrowItem(a.getMemberID(), book.getItemID()), "Borrow");
        Loan active = lib.getActiveLoan(book.getItemID());
        check(!lib.tryReturnItem(a.getMemberID(), book.getItemID(), 6), "Invalid high rating");
        check(!lib.tryReturnItem(a.getMemberID(), book.getItemID(), -1), "Invalid low rating");
        check(!lib.tryReturnItem(b.getMemberID(), book.getItemID(), 5), "Wrong borrower");
        check(lib.getActiveLoan(book.getItemID()) == active && !book.isAvailable(), "Failures preserve state");
        check(lib.tryReturnItem(a.getMemberID(), book.getItemID(), 5), "Rated return");
        check(lib.getLoanHistory().get(0).getRating() == 5 && active.getRating() == 0 && active.isActive(), "Immutable rating tied to completed loan");
        check(!lib.tryReturnItem(a.getMemberID(), book.getItemID(), 1), "Repeat cannot overwrite rating");
        check(lib.tryBorrowItem(a.getMemberID(), book.getItemID()), "Borrow again");
        check(lib.tryReturnItem(a.getMemberID(), book.getItemID()), "Old unrated API");
        check(lib.getLoanHistory().get(1).getRating() == 0, "Skip unrated");
        check(lib.tryBorrowItem(a.getMemberID(), magazine.getItemID()), "Borrow magazine");
        check(!lib.tryReturnItem(a.getMemberID(), magazine.getItemID(), 4), "No magazine rating");
        check(lib.tryReturnItem(a.getMemberID(), magazine.getItemID(), 0), "Magazine skip");
        Path file = Files.createTempFile("librix-rating-", ".xml"); Files.delete(file);
        Path old = file.resolveSibling(file.getFileName() + ".legacy");
        try {
            XmlLibraryStorage.save(lib, file);
            check(XmlLibraryStorage.load(file).getLoanHistory().get(0).getRating() == 5, "Rating persisted");
            String xml = Files.readString(file);
            Files.writeString(old, xml.replace("version=\"6\"", "version=\"5\"").replaceAll(" rating=\"[0-5]\"", ""));
            check(XmlLibraryStorage.load(old).getLoanHistory().get(0).getRating() == 0, "Legacy defaults unrated");
            for (String invalid : new String[] {xml.replace("rating=\"5\"", "rating=\"6\""),
                    xml.replaceFirst("<returnedAt>[^<]*</returnedAt>", "<returnedAt null=\"true\"/>")}) {
                Files.writeString(old, invalid);
                try { XmlLibraryStorage.load(old); throw new AssertionError("Accepted invalid rating state"); }
                catch (java.io.IOException expected) { checks++; }
            }
        } finally { Files.deleteIfExists(file); Files.deleteIfExists(old); }
        System.out.println("PASS: " + checks + " rating checks");
    }
}
