import library.Book;
import library.BookRecommendations;
import library.Library;
import library.Magazine;
import library.Member;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

public class RecommendationChecks {
    private static int checks;
    private static void check(boolean result, String message) {
        checks++;
        if (!result) throw new AssertionError(message);
    }
    private static void read(Library library, Member member, Book book) {
        check(library.tryBorrowItem(member.getMemberID(), book.getItemID()), "Borrow fixture");
        check(library.tryReturnItem(member.getMemberID(), book.getItemID()), "Return fixture");
    }
    public static void main(String[] args) {
        Library library = new Library(20, 3, Clock.fixed(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC));
        Member reader = new Member("Main", "Reader"), other = new Member("Other", "Reader"), cold = new Member("New", "Reader");
        library.addMember(reader); library.addMember(other); library.addMember(cold);
        Book seen = new Book("Read", "Writer"), both = new Book("Both", " writer ");
        Book category = new Book("Category", "Different"), author = new Book("Author", "WRITER");
        Book popular = new Book("Popular", "Unrelated"), unavailable = new Book("Unavailable", "Writer");
        Book blank = new Book(null, null), tie1 = new Book("Same", ""), tie2 = new Book("Same", "");
        for (Book book : List.of(seen, both, category, author, popular, unavailable, blank, tie1, tie2)) library.addItem(book);
        library.addItem(new Magazine("Magazine", "2026"));
        library.setBookCategory(seen.getItemID(), "Science");
        library.setBookCategory(both.getItemID(), " science ");
        library.setBookCategory(category.getItemID(), "SCIENCE");
        read(library, reader, seen);
        read(library, other, popular); read(library, other, popular);
        check(library.tryBorrowItem(other.getMemberID(), unavailable.getItemID()), "Unavailable fixture");
        List<BookRecommendations.Suggestion> suggestions = BookRecommendations.forMember(library, reader.getMemberID());
        check(suggestions.size() == 6, "Limit six");
        check(suggestions.get(0).book() == both, "Both affinities first");
        check(suggestions.get(1).book() == category && suggestions.get(2).book() == author, "Category weighted above author");
        check(suggestions.get(3).book() == popular, "Popularity fallback");
        check(suggestions.stream().noneMatch(value -> value.book() == seen || value.book() == unavailable), "Read and unavailable excluded");
        check(suggestions.get(0).reason().contains("science") && suggestions.get(0).reason().contains("writer"), "Explain affinity");
        check(BookRecommendations.forMember(library, cold.getMemberID()).get(0).book() == popular, "Cold start popularity");
        check(BookRecommendations.forMember(library, -1).isEmpty() && BookRecommendations.forMember(null, 1).isEmpty(), "Missing member/null library");
        try { suggestions.clear(); throw new AssertionError("Mutable result"); } catch (UnsupportedOperationException expected) { checks++; }
        library.editBook(seen.getItemID(), "Renamed", "Different");
        check(BookRecommendations.forMember(library, reader.getMemberID()).get(0).book() == category, "Affinity uses current metadata");
        check(library.deleteItem(seen.getItemID()), "Delete historical book");
        check(library.deleteItem(blank.getItemID()), "Remove null-title fixture for complete tie comparison");
        List<BookRecommendations.Suggestion> after = BookRecommendations.forMember(library, reader.getMemberID());
        check(after.get(0).book() == popular, "Deleted affinity metadata ignored safely");
        check(after.indexOf(after.stream().filter(value -> value.book() == tie1).findFirst().orElseThrow())
                < after.indexOf(after.stream().filter(value -> value.book() == tie2).findFirst().orElseThrow()), "Equal title resolved by ID");
        check(after.equals(BookRecommendations.forMember(library, reader.getMemberID())), "Repeat deterministic");
        System.out.println("PASS: " + checks + " recommendation checks");
    }
}
