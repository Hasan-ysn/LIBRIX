package library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Deterministic reading suggestions based on existing library history. */
public final class BookRecommendations {
    public record Suggestion(Book book, String reason) { }

    private record Ranked(Book book, int score, int popularity, String reason) { }

    private BookRecommendations() { }

    public static List<Suggestion> forMember(Library library, int memberID) {
        if (library == null || library.findMemberByID(memberID) == null) {
            return List.of();
        }
        Map<Integer, Book> books = new HashMap<>();
        for (LibraryItem item : library.getItems()) {
            if (item instanceof Book book) books.put(item.getItemID(), book);
        }
        Set<Integer> read = new HashSet<>();
        Map<String, Integer> categories = new HashMap<>();
        Map<String, Integer> authors = new HashMap<>();
        Map<Integer, Integer> popularity = new HashMap<>();
        for (Loan loan : library.getLoanHistory()) {
            popularity.merge(loan.getItemID(), 1, Integer::sum);
            if (loan.getMemberID() == memberID) {
                read.add(loan.getItemID());
                Book book = books.get(loan.getItemID());
                // Deleted books have no current metadata; their identity remains read.
                if (book != null) {
                    count(categories, book.getCategory());
                    count(authors, book.getAuthor());
                }
            }
        }
        List<Ranked> ranked = new ArrayList<>();
        for (Book book : books.values()) {
            if (!book.isAvailable() || read.contains(book.getItemID())) continue;
            int category = categories.getOrDefault(normalize(book.getCategory()), 0);
            int author = authors.getOrDefault(normalize(book.getAuthor()), 0);
            int count = popularity.getOrDefault(book.getItemID(), 0);
            String reason;
            if (category > 0 && author > 0) {
                reason = "Matches your reading in " + book.getCategory().strip()
                        + " and books by " + book.getAuthor().strip();
            } else if (category > 0) {
                reason = "More from " + book.getCategory().strip() + ", a category you have borrowed";
            } else if (author > 0) {
                reason = "More by " + book.getAuthor().strip() + ", an author you have borrowed";
            } else if (count > 0) {
                reason = "Popular with readers: borrowed " + count + (count == 1 ? " time" : " times");
            } else {
                reason = "An available book to explore";
            }
            ranked.add(new Ranked(book, 2 * category + author, count, reason));
        }
        ranked.sort(Comparator.comparingInt(Ranked::score).reversed()
                .thenComparing(Comparator.comparingInt(Ranked::popularity).reversed())
                .thenComparing(value -> normalize(value.book().getTitle()))
                .thenComparingInt(value -> value.book().getItemID()));
        List<Suggestion> result = new ArrayList<>();
        for (int i = 0; i < Math.min(6, ranked.size()); i++) {
            Ranked value = ranked.get(i);
            result.add(new Suggestion(value.book(), value.reason()));
        }
        return List.copyOf(result);
    }

    private static void count(Map<String, Integer> counts, String value) {
        String key = normalize(value);
        if (!key.isEmpty()) counts.merge(key, 1, Integer::sum);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
}
