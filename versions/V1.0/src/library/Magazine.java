package library;

public class Magazine extends LibraryItem {
    private String issueDate;

    public Magazine() {
        this("", "");
    }

    public Magazine(String title, String issueDate) {
        super(title);
        this.issueDate = issueDate;
    }

    public String getIssueDate() {
        return issueDate;
    }

    @Override
    public String toString() {
        return super.toString() + ", Issue Date: " + issueDate;
    }
}
