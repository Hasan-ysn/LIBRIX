package library;

public class Demo {
    public static void main(String[] args) {
        Library library = new Library(10, 10);

        Member member1 = new Member("John", "Doe");
        Member member2 = new Member("Jane", "Smith");
        library.addMember(member1);
        library.addMember(member2);

        LibraryItem book1 = new Book("The Great Gatsby", "F. Scott Fitzgerald");
        LibraryItem magazine1 = new Magazine("National Geographic", "July 2023");
        library.addItem(book1);
        library.addItem(magazine1);

        library.borrowItem(member1.getMemberID(), book1.getItemID());
        library.returnItem(member1.getMemberID(), book1.getItemID());
        library.printAllItems();
    }
}
