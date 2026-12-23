package library;

public class Library {
    private LibraryItem[] items;
    private Member[] members;
    private int itemCount;
    private int memberCount;

    public Library(int maxItems, int maxMembers) {
        if (maxItems < 0 || maxMembers < 0) {
            throw new IllegalArgumentException("Library capacities cannot be negative.");
        }
        this.items = new LibraryItem[maxItems];
        this.members = new Member[maxMembers];
        this.itemCount = 0;
        this.memberCount = 0;
    }

    public void addItem(LibraryItem item) {
        if (item == null) {
            System.out.println("Cannot add a null item.");
            return;
        }
        if (searchItemByID(item.getItemID()) != null) {
            System.out.println("Item already exists in the library: " + item.getItemID());
            return;
        }
        if (itemCount >= items.length) {
            System.out.println("Library is full. Cannot add more items.");
            return;
        }
        items[itemCount] = item;
        itemCount++;
        System.out.println("Item added: " + item);
    }

    public void addMember(Member member) {
        if (member == null) {
            System.out.println("Cannot add a null member.");
            return;
        }
        if (findMemberByID(member.getMemberID()) != null) {
            System.out.println("Member already exists in the library: " + member.getMemberID());
            return;
        }
        if (memberCount >= members.length) {
            System.out.println("Library has reached maximum member capacity.");
            return;
        }
        members[memberCount] = member;
        memberCount++;
        System.out.println("Member added: " + member);
    }

    public LibraryItem searchItemByID(int itemID) {
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getItemID() == itemID) {
                return items[i];
            }
        }
        return null;
    }

    public Member findMemberByID(int memberID) {
        for (int i = 0; i < memberCount; i++) {
            if (members[i].getMemberID() == memberID) {
                return members[i];
            }
        }
        return null;
    }

    public void printAllItems() {
        System.out.println("Library Items:");
        if (itemCount == 0) {
            System.out.println("No items in the library.");
            return;
        }
        for (int i = 0; i < itemCount; i++) {
            System.out.println(items[i]);
        }
    }

    public void borrowItem(int memberID, int itemID) {
        Member member = findMemberByID(memberID);
        LibraryItem item = searchItemByID(itemID);
        if (member == null) {
            System.out.println("Member not found: " + memberID);
            return;
        }
        if (item == null) {
            System.out.println("Item not found: " + itemID);
            return;
        }
        item.borrowItem(itemID);
    }

    public void returnItem(int memberID, int itemID) {
        Member member = findMemberByID(memberID);
        LibraryItem item = searchItemByID(itemID);
        if (member == null) {
            System.out.println("Member not found: " + memberID);
            return;
        }
        if (item == null) {
            System.out.println("Item not found: " + itemID);
            return;
        }
        item.returnItem(itemID);
    }
}
