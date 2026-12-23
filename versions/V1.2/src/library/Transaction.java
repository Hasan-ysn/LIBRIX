package library;

public interface Transaction {
    void borrowItem(int itemID);

    void returnItem(int itemID);
}
