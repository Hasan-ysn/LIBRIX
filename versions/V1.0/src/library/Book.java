package library;

public class Book extends LibraryItem {
    private String author;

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

    @Override
    public String toString() {
        return super.toString() + ", Author: " + author;
    }
}
