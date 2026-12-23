package library;

public class LibraryItem implements Transaction {
    // Inherited construction shares one ID sequence across all item types.
    private static int nextItemID = 1;

    private int itemID;
    private String title;
    private boolean available;
    private Library owner;
    private boolean libraryTransaction;
    private boolean retired;

    boolean isRetired() {
        return retired;
    }

    void retire(Library library) {
        if (owner != library || !available || libraryTransaction) {
            throw new IllegalStateException("Item cannot be retired in this state.");
        }
        retired = true;
    }

    void updateTitle(String title) {
        this.title = title;
    }

    public LibraryItem() {
        this("");
    }

    public LibraryItem(String title) {
        if (nextItemID == Integer.MAX_VALUE) {
            throw new IllegalStateException("Item IDs are exhausted.");
        }
        this.itemID = nextItemID++;
        this.title = title;
        this.available = true;
    }

    LibraryItem(int itemID, String title, boolean available) {
        this.itemID = itemID;
        this.title = title;
        this.available = available;
    }

    static int nextID() {
        return nextItemID;
    }

    static void advanceNextID(int nextID) {
        nextItemID = Math.max(nextItemID, nextID);
    }

    String titleForStorage() {
        return title;
    }

    boolean hasDifferentOwner(Library library) {
        return owner != null && owner != library;
    }

    void attachTo(Library library) {
        if (library == null || retired || hasDifferentOwner(library)) {
            throw new IllegalStateException("Item already belongs to another library.");
        }
        owner = library;
    }

    void beginLibraryTransaction(Library library) {
        if (owner != library || libraryTransaction) {
            throw new IllegalStateException("Invalid item transaction context.");
        }
        libraryTransaction = true;
    }

    void endLibraryTransaction(Library library) {
        if (owner == library) {
            libraryTransaction = false;
        }
    }

    void restoreAvailability(Library library, boolean available) {
        if (owner != library || !libraryTransaction) {
            throw new IllegalStateException("Invalid item rollback context.");
        }
        this.available = available;
    }

    public int getItemID() {
        return itemID;
    }

    public String getTitle() {
        return title;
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
        if (retired) {
            System.out.println("Deleted items cannot be borrowed.");
            return;
        }
        if (owner != null && !libraryTransaction) {
            System.out.println("Managed items must be borrowed through their library.");
            return;
        }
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
        if (retired) {
            System.out.println("Deleted items cannot be returned.");
            return;
        }
        if (owner != null && !libraryTransaction) {
            System.out.println("Managed items must be returned through their library.");
            return;
        }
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
