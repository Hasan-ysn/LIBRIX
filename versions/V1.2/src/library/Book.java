package library;

public class Book extends LibraryItem {
    private String author;
    private String category = "";

    public String getCategory() {
        return category;
    }

    void updateCategory(String category) {
        this.category = category;
    }

    public Book() {
        this("", "");
    }

    public Book(String title, String author) {
        super(title);
        this.author = author;
    }

    public String getAuthor() {
        return author;
    }

    void updateDetails(String title, String author) {
        updateTitle(title);
        this.author = author;
    }

    Book(int itemID, String title, boolean available, String author) {
        super(itemID, title, available);
        this.author = author;
    }

    @Override
    public String toString() {
        return super.toString() + ", Author: " + author;
    }
}
