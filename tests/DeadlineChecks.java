import library.*;
import java.time.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.List;

public class DeadlineChecks {
    private static int checks;
    private static void check(boolean ok,String label){ checks++; if(!ok)throw new AssertionError(label); }
    private static class TestClock extends Clock {
        Instant now=Instant.parse("2026-12-01T10:00:00Z");
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId zone){return this;}
        public Instant instant(){return now;}
    }
    private static void rejects(Path file,String xml)throws Exception{
        Files.writeString(file,xml);
        try{XmlLibraryStorage.load(file);throw new AssertionError("Invalid deadline XML accepted");}catch(IOException expected){checks++;}
    }
    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[0]);Files.createDirectories(dir);
        TestClock clock=new TestClock();
        Library lib=new Library(5,1,clock);
        Member member=new Member("Deadline","Reader");lib.addMember(member);
        Book first=new Book("First","Author"),second=new Book("Second","Author");
        lib.addItem(first);lib.addItem(second);
        check(lib.getLoanPeriodDays()==7,"Approved default7");
        lib.borrowItem(member.getMemberID(),first.getItemID());
        Loan loan=lib.getActiveLoan(first.getItemID());
        check(loan.hasDeadline() && loan.getDueDate().equals(LocalDate.of(2026,12,8)),"December1 gives December8 due date");
        check(loan.getLoanPeriodDays()==7,"Per-loan period snapshot");
        check(loan.getDeadlineZone().equals(ZoneId.of("Asia/Beirut")),"Beirut deadline zone");
        check(!loan.isOverdue(Instant.parse("2026-12-08T21:59:59.999999999Z")),"Entire Beirut due date allowed");
        check(loan.isOverdue(Instant.parse("2026-12-08T22:00:00Z")),"Overdue at Beirut next midnight");
        clock.now=Instant.parse("2026-12-08T21:59:59Z");
        check(lib.getOverdueLoans().isEmpty(),"Before boundary no current overdue");
        clock.now=Instant.parse("2026-12-08T22:00:00Z");
        List<Loan> overdue=lib.getOverdueLoans();
        check(overdue.size()==1 && overdue.get(0).getLoanID()==loan.getLoanID(),"Dynamic overdue list");
        try{overdue.clear();throw new AssertionError("Mutable overdue list");}catch(UnsupportedOperationException expected){checks++;}
        lib.setLoanPeriodDays(14);
        check(lib.getLoanPeriodDays()==14 && loan.getDueDate().equals(LocalDate.of(2026,12,8)),"Changing default preserves earlier due date");
        lib.borrowItem(member.getMemberID(),second.getItemID());
        Loan longer=lib.getActiveLoan(second.getItemID());
        check(longer.getDueDate().equals(LocalDate.of(2026,12,23)) && longer.getLoanPeriodDays()==14,"New loan uses changed default");
        for(int bad:new int[]{0,-1,3651,Integer.MAX_VALUE}){
            try{lib.setLoanPeriodDays(bad);throw new AssertionError("Invalid period accepted");}catch(IllegalArgumentException expected){checks++;}
            check(lib.getLoanPeriodDays()==14,"Invalid period leaves setting unchanged");
        }
        lib.returnItem(member.getMemberID(),first.getItemID());
        Loan returned=lib.getLoanHistory().get(0);
        check(returned.getDueDate().equals(loan.getDueDate()) && returned.getLoanPeriodDays()==7,"Return preserves deadline");
        check(!returned.isOverdue(Instant.parse("2030-01-01T00:00:00Z")) && lib.getOverdueLoans().isEmpty(),"Returned loan not currently overdue");
        check(overdue.size()==1,"Prior overdue list detached");
        Path file=dir.resolve("deadlines.xml");XmlLibraryStorage.save(lib,file);
        Library loaded=XmlLibraryStorage.load(file,clock);
        check(loaded.getLoanPeriodDays()==14,"Library default persisted");
        check(loaded.getLoanHistory().get(0).getDueDate().equals(LocalDate.of(2026,12,8)),"Completed deadline persisted");
        check(loaded.getActiveLoan(second.getItemID()).getDueDate().equals(LocalDate.of(2026,12,23)),"Active deadline persisted");
        String xml=Files.readString(file);Path invalid=dir.resolve("invalid.xml");
        rejects(invalid,xml.replace("2026-12-08","2026-12-07"));
        rejects(invalid,xml.replace("2026-12-08","not-a-date"));
        rejects(invalid,xml.replace("Asia/Beirut","UTC"));
        rejects(invalid,xml.replace("loanPeriodDays=\"7\"","loanPeriodDays=\"0\""));
        rejects(invalid,xml.replace("loanPeriodDays=\"14\"","loanPeriodDays=\"3651\""));
        clock.now=null;
        try{lib.getOverdueLoans();throw new AssertionError("Invalid query clock concealed");}catch(IllegalStateException expected){checks++;}
        clock.now=Instant.parse("2026-03-22T10:00:00Z");
        Library dst=new Library(1,1,clock);dst.addMember(member);Book spring=new Book("DST","Author");dst.addItem(spring);
        dst.borrowItem(member.getMemberID(),spring.getItemID());Loan dstLoan=dst.getActiveLoan(spring.getItemID());
        check(dstLoan.getDueDate().equals(LocalDate.of(2026,3,29)),"Calendar duration across DST");
        check(!dstLoan.isOverdue(Instant.parse("2026-03-29T20:59:59Z")),"DST due date ends at local midnight");
        check(dstLoan.isOverdue(Instant.parse("2026-03-29T21:00:00Z")),"DST midnight uses Beirut offset");
        clock.now=Instant.parse("2028-02-25T10:00:00Z");
        Library leap=new Library(1,1,clock);leap.addMember(member);Book leapBook=new Book("Leap","Author");leap.addItem(leapBook);leap.borrowItem(member.getMemberID(),leapBook.getItemID());
        check(leap.getActiveLoan(leapBook.getItemID()).getDueDate().equals(LocalDate.of(2028,3,3)),"Leap day calendar arithmetic");
        // Schema2 stored no deadlines: keep original records without inventing one.
        String old="<librarySnapshot version=\"2\" itemCapacity=\"1\" memberCapacity=\"1\" nextMemberID=\"2\" nextItemID=\"2\" nextLoanID=\"2\"><members><member id=\"1\"><firstName>Old</firstName><lastName>Reader</lastName></member></members><items><item id=\"1\" type=\"book\" available=\"false\"><title>Old</title><author>A</author></item></items><loans><loan id=\"1\" memberID=\"1\" itemID=\"1\"><borrowedAt>2020-01-01T00:00:00Z</borrowedAt><returnedAt null=\"true\"/><memberNameSnapshot>Old Reader</memberNameSnapshot><itemTitleSnapshot>Old</itemTitleSnapshot></loan></loans></librarySnapshot>";
        Path legacy=dir.resolve("schema2.xml");Files.writeString(legacy,old);
        clock.now=Instant.parse("2026-12-01T10:00:00Z");Library migrated=XmlLibraryStorage.load(legacy,clock);Loan oldLoan=migrated.getActiveLoan(1);
        check(!oldLoan.hasDeadline() && oldLoan.getDueDate()==null && oldLoan.getLoanPeriodDays()==0,"Legacy deadline remains unknown");
        check(!oldLoan.isOverdue(clock.now) && migrated.getOverdueLoans().isEmpty(),"Unknown deadline never falsely overdue");
        check(Files.readString(legacy).equals(old),"Migration does not rewrite original");
        XmlLibraryStorage.save(migrated,dir.resolve("migrated.xml"));
        check(!XmlLibraryStorage.load(dir.resolve("migrated.xml")).getActiveLoan(1).hasDeadline(),"Unknown deadline schema3 roundtrip");
        migrated.returnItem(1,1);migrated.borrowItem(1,1);
        check(migrated.getActiveLoan(1).getDueDate().equals(LocalDate.of(2026,12,8)),"New borrowing after legacy load gets7days");
        clock.now=Instant.MAX;
        Library overflow=new Library(1,1,clock);overflow.addMember(member);Book extreme=new Book("Extreme","A");overflow.addItem(extreme);
        overflow.borrowItem(member.getMemberID(),extreme.getItemID());
        check(extreme.isAvailable() && overflow.getLoanHistory().isEmpty(),"Deadline overflow rejects before mutation");
        clock.now=Instant.parse("2026-12-01T10:00:00Z");overflow.borrowItem(member.getMemberID(),extreme.getItemID());
        check(overflow.getActiveLoan(extreme.getItemID()).getLoanID()==1,"Rejected date overflow consumes no ID");
        System.out.println("PASS: "+checks+" deadline checks");
    }
}

