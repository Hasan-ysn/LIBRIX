import library.*;
import java.time.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.List;

public class LoanChecks {
    private static int checks;
    private static void check(boolean value, String label) {
        checks++;
        if(!value) throw new AssertionError(label);
    }
    private static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T10:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return now; }
    }
    private static void rejects(Path path,String xml) throws Exception {
        Files.writeString(path,xml);
        try { XmlLibraryStorage.load(path); throw new AssertionError("Invalid loan snapshot accepted"); }
        catch(IOException expected) { checks++; }
    }
    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]);
        Files.createDirectories(dir);
        TestClock clock=new TestClock();
        Library lib=new Library(4,3,clock);
        Member first=new Member("Original", "Borrower");
        Member second=new Member("Other", "Member");
        Book book=new Book("Original title", "Author");
        lib.addMember(first); lib.addMember(second); lib.addItem(book);
        check(lib.getLoanHistory().isEmpty(),"History initially empty");
        check(lib.getActiveLoan(book.getItemID())==null,"No initial active loan");
        book.borrowItem(book.getItemID());
        check(book.isAvailable() && lib.getLoanHistory().isEmpty(),"Managed direct borrow blocked");
        Library other=new Library(2,2);
        other.addItem(book);
        check(other.searchItemByID(book.getItemID())==null,"Cross-library item rejected");
        lib.borrowItem(first.getMemberID(),book.getItemID());
        Loan active=lib.getActiveLoan(book.getItemID());
        check(active!=null && active.isActive(),"Active loan created");
        check(active.getLoanID()==1,"Loan IDs start1");
        check(active.getMemberID()==first.getMemberID() && active.getItemID()==book.getItemID(),"Correct identities");
        check(active.getBorrowedAt().equals(clock.now) && active.getReturnedAt()==null,"Actual timestamp");
        check(active.getMemberNameSnapshot().equals("Original Borrower"),"Name snapshot");
        check(active.getItemTitleSnapshot().equals("Original title"),"Title snapshot");
        List<Loan> oldView=lib.getLoanHistory();
        try { oldView.clear(); throw new AssertionError("Mutable history exposed"); } catch(UnsupportedOperationException expected) {checks++;}
        first.setName("Changed","Name");
        check(active.getMemberNameSnapshot().equals("Original Borrower"),"Rename preserves snapshot");
        lib.borrowItem(second.getMemberID(),book.getItemID());
        lib.borrowItem(-1,book.getItemID());
        check(lib.getLoanHistory().size()==1,"Rejected borrow creates no history");
        lib.returnItem(second.getMemberID(),book.getItemID());
        check(!book.isAvailable() && lib.getActiveLoan(book.getItemID())==active,"Wrong borrower rejected");
        book.returnItem(book.getItemID());
        check(!book.isAvailable() && active.isActive(),"Managed direct return blocked");
        clock.now=Instant.parse("2026-12-01T09:00:00Z");
        lib.returnItem(first.getMemberID(),book.getItemID());
        check(!book.isAvailable() && lib.getLoanHistory().get(0).isActive(),"Backward return time rejected");
        clock.now=Instant.parse("2026-12-01T11:00:00Z");
        lib.returnItem(first.getMemberID(),book.getItemID());
        check(book.isAvailable() && lib.getActiveLoan(book.getItemID())==null,"Return completes lifecycle");
        Loan closed=lib.getLoanHistory().get(0);
        check(!closed.isActive() && closed.getReturnedAt().equals(clock.now),"Return timestamp");
        check(active.isActive() && oldView.get(0).isActive(),"Previously exposed records immutable");
        lib.returnItem(first.getMemberID(),book.getItemID());
        check(lib.getLoanHistory().size()==1,"Repeated return no history");
        clock.now=Instant.parse("2026-12-02T10:00:00Z");
        lib.borrowItem(second.getMemberID(),book.getItemID());
        check(lib.getActiveLoan(book.getItemID()).getLoanID()==2,"Rejected attempts consume no loan IDs");
        check(lib.getLoanHistory().size()==2 && oldView.size()==1,"History is detached snapshot");
        Path file=dir.resolve("loans.xml");
        XmlLibraryStorage.save(lib,file);
        Library loaded=XmlLibraryStorage.load(file,clock);
        check(loaded.getLoanHistory().size()==2,"Full history persisted");
        Loan restored=loaded.getActiveLoan(book.getItemID());
        check(restored.getMemberID()==second.getMemberID() && restored.getLoanID()==2,"Active borrower restored");
        check(loaded.getLoanHistory().get(0).getMemberNameSnapshot().equals("Original Borrower"),"Historical names persisted");
        check(loaded.getLoanHistory().get(0).getReturnedAt().equals(Instant.parse("2026-12-01T11:00:00Z")),"Historical time persisted");
        loaded.searchItemByID(book.getItemID()).returnItem(book.getItemID());
        check(!loaded.searchItemByID(book.getItemID()).isAvailable(),"Restored item bound to Library");
        clock.now=Instant.parse("2026-12-02T11:00:00Z");
        loaded.returnItem(first.getMemberID(),book.getItemID());
        check(loaded.getActiveLoan(book.getItemID())!=null,"Restored wrong return rejected");
        loaded.returnItem(second.getMemberID(),book.getItemID());
        loaded.borrowItem(first.getMemberID(),book.getItemID());
        check(loaded.getActiveLoan(book.getItemID()).getLoanID()==3,"Loan nextID restored");
        check(loaded.getActiveLoan(book.getItemID()).getMemberNameSnapshot().equals("Changed Name"),"New loan captures updated member name");
        LibraryItem standalone=new LibraryItem("Standalone");
        standalone.borrowItem(standalone.getItemID());
        check(!standalone.isAvailable(),"Standalone interface borrow still works");
        loaded.addItem(standalone);
        check(loaded.searchItemByID(standalone.getItemID())==null,"Borrowed ownerless addition rejected");
        standalone.returnItem(standalone.getItemID());
        check(standalone.isAvailable(),"Standalone return still works");
        // Migration never guesses the borrower of an old unavailable item.
        String legacy="<librarySnapshot version=\"1\" itemCapacity=\"2\" memberCapacity=\"0\" nextMemberID=\"1\" nextItemID=\"2\"><members/><items><item id=\"1\" type=\"base\" available=\"true\"><title>Old</title></item></items></librarySnapshot>";
        Path old=dir.resolve("legacy.xml");
        Files.writeString(old,legacy);
        check(XmlLibraryStorage.load(old).getLoanHistory().isEmpty(),"Available schema1 migration");
        check(Files.readString(old).equals(legacy),"Load migration never rewrites original");
        rejects(dir.resolve("ownerless.xml"),legacy.replace("available=\"true\"","available=\"false\""));
        String xml=Files.readString(file);
        Path invalid=dir.resolve("invalid-loans.xml");
        rejects(invalid,xml.replace("nextLoanID=\"3\"","nextLoanID=\"2\""));
        rejects(invalid,xml.replace("memberID=\"2\"","memberID=\"99999\""));
        rejects(invalid,xml.replace("itemID=\"1\"","itemID=\"99999\""));
        rejects(invalid,xml.replace("available=\"false\"","available=\"true\""));
        rejects(invalid,xml.replace("2026-12-01T11:00:00Z","2026-11-30T11:00:00Z"));
        rejects(invalid,xml.replace("2026-12-01T10:00:00Z","not-an-instant"));
        rejects(invalid,xml.replace("<loans>","<loans><unknown/>"));
        check(loaded.getActiveLoan(book.getItemID()).getLoanID()==3,"Invalid loads preserve active data");
        java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("<loan\\b[^>]*id=\"2\"[^>]*>.*?</loan>",java.util.regex.Pattern.DOTALL).matcher(xml);
        if(!matcher.find()) throw new AssertionError("Active-loan fixture not found");
        String duplicate=matcher.group();
        rejects(invalid,xml.replace("</loans>",duplicate+"</loans>"));
        rejects(invalid,xml.replace("nextLoanID=\"3\"","nextLoanID=\"4\"").replace("</loans>",duplicate.replace("id=\"2\"","id=\"3\"")+"</loans>"));
        Path exhausted=dir.resolve("loan-exhausted.xml");
        Files.writeString(exhausted,xml.replace("nextLoanID=\"3\"","nextLoanID=\"2147483647\""));
        Library exhaustedLibrary=XmlLibraryStorage.load(exhausted,clock);
        exhaustedLibrary.returnItem(second.getMemberID(),book.getItemID());
        exhaustedLibrary.borrowItem(first.getMemberID(),book.getItemID());
        check(exhaustedLibrary.searchItemByID(book.getItemID()).isAvailable() && exhaustedLibrary.getLoanHistory().size()==2,"Loan ID exhaustion rejects without partial mutation");
        clock.now=null;
        loaded.returnItem(first.getMemberID(),book.getItemID());
        check(loaded.getActiveLoan(book.getItemID())!=null && !loaded.searchItemByID(book.getItemID()).isAvailable(),"Missing clock value preserves loan");
        clock.now=Instant.parse("2026-12-03T10:00:00Z");
        Library failureLibrary=new Library(2,1,clock);
        failureLibrary.addMember(first);
        Book failing=new Book("Failure test","Author") {
            @Override public void borrowItem(int id) { super.borrowItem(id); throw new IllegalStateException("Injected failure"); }
        };
        failureLibrary.addItem(failing);
        failureLibrary.borrowItem(first.getMemberID(),failing.getItemID());
        check(failing.isAvailable() && failureLibrary.getLoanHistory().isEmpty(),"Delegation failure rolls back state/history");
        try { failing.borrowItem(failing.getItemID()); } catch(IllegalStateException expected) { /* injected override still throws */ }
        check(failing.isAvailable(),"Failed delegation clears managed context");
        Book normal=new Book("Normal","Author");
        failureLibrary.addItem(normal);
        failureLibrary.borrowItem(first.getMemberID(),normal.getItemID());
        check(failureLibrary.getActiveLoan(normal.getItemID()).getLoanID()==1,"Delegation failure consumes no loan ID");
        System.out.println("PASS: "+checks+" loan checks");
    }
}



