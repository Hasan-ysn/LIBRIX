import library.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.Arrays;

/** File lifecycle, invalid data and fresh-process identity acceptance checks. */
public class StorageChecks {
    private static int checks;
    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError(label);
    }
    private static void rejects(Path file, String text) throws Exception {
        Files.writeString(file, text);
        try { XmlLibraryStorage.load(file); throw new AssertionError("Invalid XML accepted"); }
        catch (IOException expected) { checks++; }
    }
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[1]);
        Files.createDirectories(dir);
        Path file = dir.resolve("library.xml");
        if (args[0].equals("write")) {
            Library lib = new Library(8, 7);
            Member member = new Member("حسن & <Ali>", "Yassin\nSecond");
            lib.addMember(member);
            Book book = new Book("Java <&> \"كتاب\"", "Author & One\rEnd");
            lib.addItem(book);
            lib.addItem(new Magazine("", null));
            lib.addItem(new LibraryItem(null));
            lib.addMember(new Member(null, ""));
            lib.borrowItem(member.getMemberID(), book.getItemID());
            for (int i=0; i<8; i++) { new Member(); new Book(); }
            XmlLibraryStorage.save(lib, file);
            check(Files.exists(file), "Initial save");
            // Identical second save creates a known-good backup.
            byte[] original = Files.readAllBytes(file);
            XmlLibraryStorage.save(lib, file);
            check(Arrays.equals(original,Files.readAllBytes(dir.resolve("library.xml.bak"))), "Backup contains old primary");
        } else if (args[0].equals("read")) {
            Library lib = XmlLibraryStorage.load(file);
            check(lib.findMemberByID(1).getName().equals("حسن & <Ali> Yassin\nSecond"), "Unicode/whitespace name round trip");
            check(lib.findMemberByID(1).getName().charAt(0) == 0x062d, "Known Arabic code point preserved");
            check(lib.searchItemByID(1).toString().contains("\u0643\u062a\u0627\u0628"), "Known Arabic title preserved");
            check(lib.searchItemByID(1) instanceof Book, "Book subtype");
            check(lib.searchItemByID(2) instanceof Magazine, "Magazine subtype");
            check(lib.searchItemByID(3).getClass() == LibraryItem.class, "Concrete base subtype");
            check(((Book)lib.searchItemByID(1)).getAuthor().equals("Author & One\rEnd"), "Author round trip");
            check(((Magazine)lib.searchItemByID(2)).getIssueDate() == null, "Null issueDate preserved");
            check(lib.searchItemByID(3).toString().contains("Title: null"), "Null title preserved");
            check(!lib.searchItemByID(1).isAvailable(), "Borrowed availability persisted");
            check(lib.getActiveLoan(1) != null && lib.getActiveLoan(1).getMemberID() == 1, "Borrower survives fresh JVM restart");
            check(lib.getLoanHistory().size() == 1, "History survives fresh JVM restart");
            check(lib.searchItemByID(2).isAvailable(), "Available state persisted");
            check(new Member().getMemberID() == 11, "Restart member high-water includes unsaved objects");
            check(new Book().getItemID() == 12, "Restart shared item high-water includes unsaved objects");
            lib.returnItem(1,1);
            XmlLibraryStorage.save(lib, dir.resolve("returned.xml"));
            check(XmlLibraryStorage.load(dir.resolve("returned.xml")).searchItemByID(1).isAvailable(), "Return survives save/load");
            check(new Member().getMemberID() == 12, "Load never rolls counters backward");
            check(new Magazine().getItemID() == 13, "Item load never rolls counter backward");
            String xml = Files.readString(file);
            Path invalid = dir.resolve("invalid.xml");
            int beforeMember = new Member().getMemberID();
            int beforeItem = new LibraryItem().getItemID();
            rejects(invalid, "<broken>");
            rejects(invalid, xml.replace("version=\"6\"", "version=\"99\""));
            rejects(invalid, xml.replace("type=\"book\"", "type=\"unknown\""));
            rejects(invalid, xml.replace("<member id=\"2\"", "<member id=\"1\""));
            rejects(invalid, xml.replace("id=\"2\" type=\"magazine\"", "id=\"1\" type=\"magazine\""));
            rejects(invalid, xml.replace("<member id=\"1\"", "<member id=\"0\""));
            rejects(invalid, xml.replace("nextMemberID=\"11\"", "nextMemberID=\"1\""));
            rejects(invalid, xml.replace("itemCapacity=\"8\"", "itemCapacity=\"1\""));
            rejects(invalid, xml.replace("memberCapacity=\"7\"", "memberCapacity=\"100001\""));
            rejects(invalid, xml.replace("available=\"false\"", "available=\"maybe\""));
            rejects(invalid, xml.replace("<members>", "<members unexpected=\"yes\">"));
            rejects(invalid, xml.replace("</members>", "<unexpected/></members>"));
            rejects(invalid, "<!DOCTYPE librarySnapshot [<!ENTITY x SYSTEM 'file:///nonexistent-librix-secret'>]>" + xml.replaceFirst("<\\?xml[^>]*\\?>", ""));
            Files.writeString(invalid, "x".repeat(5*1024*1024+1));
            try { XmlLibraryStorage.load(invalid); throw new AssertionError("Oversize accepted"); } catch(IOException expected) { checks++; }
            check(new Member().getMemberID() == beforeMember+1, "Rejected loads do not consume member IDs");
            check(new LibraryItem().getItemID() == beforeItem+1, "Rejected loads do not consume item IDs");
            check(lib.searchItemByID(1).isAvailable(), "Failed loads do not mutate current library");
            Path corrupt = dir.resolve("corrupt.xml");
            Files.writeString(corrupt,"<broken>");
            try { XmlLibraryStorage.save(lib,corrupt); throw new AssertionError("Corrupt primary overwritten"); } catch(IOException expected) { checks++; }
            check(Files.readString(corrupt).equals("<broken>"), "Corrupt primary retained");
            Path blocked = dir.resolve("blocked.xml");
            Files.writeString(blocked, xml);
            Path backupDirectory = dir.resolve("blocked.xml.bak");
            Files.createDirectories(backupDirectory);
            Files.writeString(backupDirectory.resolve("keep.txt"),"occupied");
            try { XmlLibraryStorage.save(lib,blocked); throw new AssertionError("Blocked backup succeeded"); } catch(IOException expected) { checks++; }
            check(Files.readString(blocked).equals(xml), "Backup failure preserves primary");
            Library backup = XmlLibraryStorage.load(dir.resolve("library.xml.bak"));
            check(!backup.searchItemByID(1).isAvailable(), "Explicit backup recovery");
            Library zero = new Library(0,0);
            XmlLibraryStorage.save(zero,dir.resolve("zero.xml"));
            check(XmlLibraryStorage.load(dir.resolve("zero.xml")).searchItemByID(1) == null, "Zero-capacity empty round trip");
            check(Files.readString(file).equals(xml), "Unrelated files retained");
            Library invalidText = new Library(1,0);
            invalidText.addItem(new Book("bad\u0001", "author"));
            byte[] beforeSaveFailure = Files.readAllBytes(file);
            try { XmlLibraryStorage.save(invalidText,file); throw new AssertionError("Invalid XML character saved"); } catch(IOException expected) { checks++; }
            check(Arrays.equals(beforeSaveFailure,Files.readAllBytes(file)), "Invalid field save preserves primary");
            Library unsupported = new Library(1,0);
            unsupported.addItem(new Book("custom", "author") {});
            try { XmlLibraryStorage.save(unsupported,file); throw new AssertionError("Unknown subclass flattened"); } catch(IOException expected) { checks++; }
            check(Arrays.equals(beforeSaveFailure,Files.readAllBytes(file)), "Unsupported subtype preserves primary");
            Path exhausted = dir.resolve("exhausted.xml");
            Files.writeString(exhausted, xml.replace("nextMemberID=\"11\"", "nextMemberID=\"2147483647\"").replace("nextItemID=\"12\"", "nextItemID=\"2147483647\""));
            XmlLibraryStorage.load(exhausted);
            try { new Member(); throw new AssertionError("Member ID overflow accepted"); } catch(IllegalStateException expected) { checks++; }
            try { new Book(); throw new AssertionError("Item ID overflow accepted"); } catch(IllegalStateException expected) { checks++; }
        } else throw new IllegalArgumentException("write or read expected");
        System.out.println("PASS: " + checks + " storage checks (" + args[0] + ")");
    }
}

