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

    void updateDetails(String title, String issueDate) {
        updateTitle(title);
        this.issueDate = issueDate;
    }

    Magazine(int itemID, String title, boolean available, String issueDate) {
        super(itemID, title, available);
        this.issueDate = issueDate;
    }

    @Override
    public String toString() {
        return super.toString() + ", Issue Date: " + issueDate;
    }
}
