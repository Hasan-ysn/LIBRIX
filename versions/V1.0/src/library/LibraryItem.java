package library;

public class LibraryItem implements Transaction {
    // Inherited construction shares one ID sequence across all item types.
    private static int nextItemID = 1;

    private int itemID;
    private String title;
    private boolean available;

    public LibraryItem() {
        this("");
    }

    public LibraryItem(String title) {
        this.itemID = nextItemID++;
        this.title = title;
        this.available = true;
    }

    public int getItemID() {
        return itemID;
    }

    public boolean isAvailable() {
        return available;
    }

    @Override
    public String toString() {
        return "Item ID: " + itemID + ", Title: " + title
                + ", Available: " + available;
    }

    @Override
    public void borrowItem(int itemID) {
        if (itemID != this.itemID) {
            System.out.println("Item ID does not match this item: " + itemID);
            return;
        }
        if (!available) {
            System.out.println("Item is already borrowed: " + title);
            return;
        }
        available = false;
        System.out.println("Item borrowed: " + title);
    }

    @Override
    public void returnItem(int itemID) {
        if (itemID != this.itemID) {
            System.out.println("Item ID does not match this item: " + itemID);
            return;
        }
        if (available) {
            System.out.println("Item is already available: " + title);
            return;
        }
        available = true;
        System.out.println("Item returned: " + title);
    }
}
