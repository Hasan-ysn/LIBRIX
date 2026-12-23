package library;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

public class Library {
    private LibraryItem[] items;
    private Member[] members;
    private int itemCount;
    private int memberCount;
    private final Clock clock;
    private final List<Loan> loans;
    private int nextLoanID;
    private int loanPeriodDays;
    private final Set<Integer> retiredMemberIDs = new HashSet<>();

    public Library(int maxItems, int maxMembers) {
        this(maxItems, maxMembers, Clock.systemUTC());
    }

    public Library(int maxItems, int maxMembers, Clock clock) {
        if (maxItems < 0 || maxMembers < 0) {
            throw new IllegalArgumentException("Library capacities cannot be negative.");
        }
        if (clock == null) {
            throw new IllegalArgumentException("A clock is required.");
        }
        this.clock = clock;
        this.loans = new ArrayList<>();
        this.nextLoanID = 1;
        this.loanPeriodDays = 7;
        this.items = new LibraryItem[maxItems];
        this.members = new Member[maxMembers];
        this.itemCount = 0;
        this.memberCount = 0;
    }

    public void addItem(LibraryItem item) {
        tryAddItem(item);
    }

    public boolean tryAddItem(LibraryItem item) {
        if (item == null) {
            System.out.println("Cannot add a null item.");
            return false;
        }
        if (item.isRetired()) {
            System.out.println("Cannot register a deleted item.");
            return false;
        }
        if (searchItemByID(item.getItemID()) != null) {
            System.out.println("Item already exists in the library: " + item.getItemID());
            return false;
        }
        if (itemCount >= items.length) {
            System.out.println("Library is full. Cannot add more items.");
            return false;
        }
        if (item.hasDifferentOwner(this)) {
            System.out.println("Item belongs to another library: " + item.getItemID());
            return false;
        }
        if (!item.isAvailable()) {
            System.out.println("Cannot register an item borrowed outside this library.");
            return false;
        }
        item.attachTo(this);
        items[itemCount] = item;
        itemCount++;
        System.out.println("Item added: " + item);
        return true;
    }

    public void addMember(Member member) {
        tryAddMember(member);
    }

    public boolean tryAddMember(Member member) {
        if (member == null) {
            System.out.println("Cannot add a null member.");
            return false;
        }
        if (retiredMemberIDs.contains(member.getMemberID())) {
            System.out.println("Cannot register a member deleted from this library.");
            return false;
        }
        if (findMemberByID(member.getMemberID()) != null) {
            System.out.println("Member already exists in the library: " + member.getMemberID());
            return false;
        }
        if (memberCount >= members.length) {
            System.out.println("Library has reached maximum member capacity.");
            return false;
        }
        members[memberCount] = member;
        memberCount++;
        System.out.println("Member added: " + member);
        return true;
    }

    public LibraryItem searchItemByID(int itemID) {
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getItemID() == itemID) {
                return items[i];
            }
        }
        return null;
    }

    public List<LibraryItem> getItems() {
        List<LibraryItem> snapshot = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            snapshot.add(items[i]);
        }
        return List.copyOf(snapshot);
    }

    public List<Member> getMembers() {
        List<Member> snapshot = new ArrayList<>();
        for (int i = 0; i < memberCount; i++) {
            snapshot.add(members[i]);
        }
        return List.copyOf(snapshot);
    }

    public boolean setBookCategory(int itemID, String category) {
        LibraryItem item = searchItemByID(itemID);
        if (!(item instanceof Book) || category == null) {
            return false;
        }
        try {
            LibrarySnapshot.validateText(category);
        } catch (IOException exception) {
            return false;
        }
        ((Book) item).updateCategory(category);
        return true;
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
        tryBorrowItem(memberID, itemID);
    }

    public boolean tryBorrowItem(int memberID, int itemID) {
        Member member = findMemberByID(memberID);
        LibraryItem item = searchItemByID(itemID);
        if (member == null) {
            System.out.println("Member not found: " + memberID);
            return false;
        }
        if (item == null) {
            System.out.println("Item not found: " + itemID);
            return false;
        }
        if (!item.isAvailable() || getActiveLoan(itemID) != null) {
            System.out.println("Item is already borrowed: " + item.titleForStorage());
            return false;
        }
        if (getRemainingLoanSlots(memberID) == 0) {
            System.out.println("A member may have at most 3 active loans.");
            return false;
        }
        if (loans.size() >= LibrarySnapshot.MAX_LOANS || nextLoanID == Integer.MAX_VALUE) {
            System.out.println("Loan history capacity or ID limit has been reached.");
            return false;
        }
        Instant borrowedAt = transactionTime();
        if (borrowedAt == null) {
            return false;
        }
        Loan loan;
        try {
            LocalDate dueDate = borrowedAt.atZone(Loan.deadlineZone()).toLocalDate().plusDays(loanPeriodDays);
            loan = new Loan(nextLoanID, memberID, itemID, borrowedAt, null,
                    member.getName(), item.titleForStorage(), dueDate, loanPeriodDays);
        } catch (RuntimeException exception) {
            System.out.println("The loan deadline cannot be represented for this borrowing time.");
            return false;
        }
        if (changeAvailability(item, true)) {
            loans.add(loan);
            nextLoanID++;
            return true;
        }
        return false;
    }

    public void returnItem(int memberID, int itemID) {
        tryReturnItem(memberID, itemID);
    }

    public int getRemainingLoanSlots(int memberID) {
        if (findMemberByID(memberID) == null) {
            return 0;
        }
        int active = 0;
        for (Loan loan : loans) {
            if (loan.isActive() && loan.getMemberID() == memberID) {
                active++;
            }
        }
        return Math.max(0, 3 - active);
    }

    /** Borrows the complete selection, or leaves item, history and ID state unchanged. */
    public boolean tryBorrowItems(int memberID, List<Integer> itemIDs) {
        Member member = findMemberByID(memberID);
        if (member == null || itemIDs == null || itemIDs.isEmpty()
                || itemIDs.size() > getRemainingLoanSlots(memberID)) {
            System.out.println("Invalid borrowing selection or the 3 active loan limit would be exceeded.");
            return false;
        }
        List<LibraryItem> selected = new ArrayList<>();
        Set<Integer> unique = new HashSet<>();
        for (Integer id : itemIDs) {
            if (id == null || !unique.add(id)) {
                System.out.println("Borrowing selection contains a missing or duplicate ID.");
                return false;
            }
            LibraryItem item = searchItemByID(id);
            if (item == null || !item.isAvailable() || getActiveLoan(id) != null) {
                System.out.println("Every selected item must exist and be available.");
                return false;
            }
            selected.add(item);
        }
        if (selected.size() > LibrarySnapshot.MAX_LOANS - loans.size()
                || (long) nextLoanID + selected.size() > Integer.MAX_VALUE) {
            System.out.println("Loan history capacity or ID limit has been reached.");
            return false;
        }
        Instant borrowedAt = transactionTime();
        if (borrowedAt == null) {
            return false;
        }
        List<Loan> pending = new ArrayList<>();
        try {
            LocalDate dueDate = borrowedAt.atZone(Loan.deadlineZone()).toLocalDate().plusDays(loanPeriodDays);
            for (int i = 0; i < selected.size(); i++) {
                LibraryItem item = selected.get(i);
                pending.add(new Loan(nextLoanID + i, memberID, item.getItemID(), borrowedAt,
                        null, member.getName(), item.titleForStorage(), dueDate, loanPeriodDays));
            }
        } catch (RuntimeException exception) {
            System.out.println("The loan deadline cannot be represented for this borrowing time.");
            return false;
        }
        int changed = 0;
        for (LibraryItem item : selected) {
            if (!changeAvailability(item, true)) {
                for (int i = 0; i < changed; i++) {
                    LibraryItem previous = selected.get(i);
                    previous.beginLibraryTransaction(this);
                    try {
                        previous.restoreAvailability(this, true);
                    } finally {
                        previous.endLibraryTransaction(this);
                    }
                }
                System.out.println("Borrowing selection failed; all previous changes were restored.");
                return false;
            }
            changed++;
        }
        loans.addAll(pending);
        nextLoanID += pending.size();
        return true;
    }

    public boolean tryReturnItem(int memberID, int itemID) {
        return tryReturnItem(memberID, itemID, 0);
    }

    public boolean tryReturnItem(int memberID, int itemID, int rating) {
        Member member = findMemberByID(memberID);
        LibraryItem item = searchItemByID(itemID);
        if (rating < 0 || rating > 5 || (rating != 0 && !(item instanceof Book))) {
            System.out.println("Feedback must be 1 to 5 stars for a book, or 0 to skip.");
            return false;
        }
        if (member == null) {
            System.out.println("Member not found: " + memberID);
            return false;
        }
        if (item == null) {
            System.out.println("Item not found: " + itemID);
            return false;
        }
        Loan active = getActiveLoan(itemID);
        if (active == null) {
            System.out.println("Item has no active loan: " + itemID);
            return false;
        }
        if (active.getMemberID() != memberID) {
            System.out.println("Only the recorded borrower may return this item.");
            return false;
        }
        Instant returnedAt = transactionTime();
        if (returnedAt == null) {
            return false;
        }
        if (returnedAt.isBefore(active.getBorrowedAt())) {
            System.out.println("Return time cannot precede borrowing time.");
            return false;
        }
        Loan completed = active.completedAt(returnedAt, rating);
        if (changeAvailability(item, false)) {
            loans.set(loans.indexOf(active), completed);
            return true;
        }
        return false;
    }

    public Loan getActiveLoan(int itemID) {
        for (Loan loan : loans) {
            if (loan.getItemID() == itemID && loan.isActive()) {
                return loan;
            }
        }
        return null;
    }

    public boolean editMember(int memberID, String firstName, String lastName) {
        Member member = findMemberByID(memberID);
        if (member == null || !validEditText(firstName, lastName)) {
            System.out.println("Member edit rejected: missing member or invalid names.");
            return false;
        }
        member.setName(firstName, lastName);
        return true;
    }

    public boolean editBook(int itemID, String title, String author) {
        LibraryItem item = searchItemByID(itemID);
        if (!(item instanceof Book) || !validEditText(title, author)) {
            System.out.println("Book edit rejected: wrong item type or invalid text.");
            return false;
        }
        ((Book) item).updateDetails(title, author);
        return true;
    }

    public boolean editMagazine(int itemID, String title, String issueDate) {
        LibraryItem item = searchItemByID(itemID);
        if (!(item instanceof Magazine) || !validEditText(title, issueDate)) {
            System.out.println("Magazine edit rejected: wrong item type or invalid text.");
            return false;
        }
        ((Magazine) item).updateDetails(title, issueDate);
        return true;
    }

    private boolean validEditText(String first, String second) {
        if (first == null || second == null || first.isBlank() || second.isBlank()) {
            return false;
        }
        try {
            LibrarySnapshot.validateText(first);
            LibrarySnapshot.validateText(second);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    public boolean deleteMember(int memberID) {
        for (Loan loan : loans) {
            if (loan.isActive() && loan.getMemberID() == memberID) {
                System.out.println("Cannot delete a member with an active loan.");
                return false;
            }
        }
        for (int i = 0; i < memberCount; i++) {
            if (members[i].getMemberID() == memberID) {
                retiredMemberIDs.add(memberID);
                for (int j = i; j < memberCount - 1; j++) {
                    members[j] = members[j + 1];
                }
                members[--memberCount] = null;
                return true;
            }
        }
        System.out.println("Member not found: " + memberID);
        return false;
    }

    public boolean deleteItem(int itemID) {
        if (getActiveLoan(itemID) != null) {
            System.out.println("Cannot delete an item with an active loan.");
            return false;
        }
        for (int i = 0; i < itemCount; i++) {
            if (items[i].getItemID() == itemID) {
                items[i].retire(this);
                for (int j = i; j < itemCount - 1; j++) {
                    items[j] = items[j + 1];
                }
                items[--itemCount] = null;
                return true;
            }
        }
        System.out.println("Item not found: " + itemID);
        return false;
    }

    public List<Loan> getLoanHistory() {
        return List.copyOf(loans);
    }

    public int getLoanPeriodDays() {
        return loanPeriodDays;
    }

    public void setLoanPeriodDays(int loanPeriodDays) {
        if (loanPeriodDays < 1 || loanPeriodDays > 3650) {
            throw new IllegalArgumentException("Loan period must be between 1 and 3650 days.");
        }
        this.loanPeriodDays = loanPeriodDays;
    }

    public List<Loan> getOverdueLoans() {
        try {
            Instant now = clock.instant();
            if (now == null) {
                throw new IllegalStateException("The clock returned no instant.");
            }
            List<Loan> overdue = new ArrayList<>();
            for (Loan loan : loans) {
                if (loan.isOverdue(now)) {
                    overdue.add(loan);
                }
            }
            return List.copyOf(overdue);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Unable to determine overdue loans from the clock.", exception);
        }
    }

    private Instant transactionTime() {
        try {
            Instant now = clock.instant();
            if (now != null) {
                return now;
            }
        } catch (RuntimeException exception) {
            // A failing clock must not create an undated loan or mutate availability.
        }
        System.out.println("The transaction clock could not provide a timestamp.");
        return null;
    }

    private boolean changeAvailability(LibraryItem item, boolean borrowing) {
        boolean previous = item.isAvailable();
        item.beginLibraryTransaction(this);
        try {
            if (borrowing) {
                item.borrowItem(item.getItemID());
            } else {
                item.returnItem(item.getItemID());
            }
            if (item.isAvailable() == borrowing) {
                System.out.println("The item transaction did not complete.");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            item.restoreAvailability(this, previous);
            System.out.println("The item transaction failed; its state was restored.");
            return false;
        } finally {
            item.endLibraryTransaction(this);
        }
    }

    LibrarySnapshot snapshot() throws IOException {
        List<LibrarySnapshot.MemberData> savedMembers = new ArrayList<>();
        for (int i = 0; i < memberCount; i++) {
            Member member = members[i];
            if (member.getClass() != Member.class) {
                throw new IOException("Unsupported member subclass for storage.");
            }
            savedMembers.add(new LibrarySnapshot.MemberData(member.getMemberID(),
                    member.firstNameForStorage(), member.lastNameForStorage()));
        }
        List<LibrarySnapshot.ItemData> savedItems = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            LibraryItem item = items[i];
            String type;
            String detail = null;
            if (item.getClass() == Book.class) {
                type = "book";
                detail = ((Book) item).getAuthor();
            } else if (item.getClass() == Magazine.class) {
                type = "magazine";
                detail = ((Magazine) item).getIssueDate();
            } else if (item.getClass() == LibraryItem.class) {
                type = "base";
            } else {
                throw new IOException("Unsupported item subclass for storage.");
            }
            savedItems.add(new LibrarySnapshot.ItemData(item.getItemID(), type,
                    item.titleForStorage(), item.isAvailable(), detail,
                    item instanceof Book ? ((Book) item).getCategory() : null));
        }
        LibrarySnapshot snapshot = new LibrarySnapshot(items.length, members.length,
                Member.nextID(), LibraryItem.nextID(), nextLoanID, loanPeriodDays,
                savedMembers, savedItems, loans);
        snapshot.validate();
        return snapshot;
    }

    static Library restore(LibrarySnapshot snapshot, Clock clock) throws IOException {
        snapshot.validate();
        Library restored = new Library(snapshot.itemCapacity, snapshot.memberCapacity, clock);
        for (LibrarySnapshot.MemberData member : snapshot.members) {
            restored.members[restored.memberCount++] =
                    new Member(member.id, member.firstName, member.lastName);
        }
        for (LibrarySnapshot.ItemData item : snapshot.items) {
            LibraryItem restoredItem;
            if (item.type.equals("book")) {
                restoredItem = new Book(item.id, item.title, item.available, item.detail);
                ((Book) restoredItem).updateCategory(item.category);
            } else if (item.type.equals("magazine")) {
                restoredItem = new Magazine(item.id, item.title, item.available, item.detail);
            } else {
                restoredItem = new LibraryItem(item.id, item.title, item.available);
            }
            restoredItem.attachTo(restored);
            restored.items[restored.itemCount++] = restoredItem;
        }
        restored.loans.addAll(snapshot.loans);
        for (Loan loan : snapshot.loans) {
            if (restored.findMemberByID(loan.getMemberID()) == null) {
                restored.retiredMemberIDs.add(loan.getMemberID());
            }
        }
        restored.nextLoanID = snapshot.nextLoanID;
        restored.loanPeriodDays = snapshot.loanPeriodDays;
        // Commit counters only after the complete validated library exists.
        Member.advanceNextID(snapshot.nextMemberID);
        LibraryItem.advanceNextID(snapshot.nextItemID);
        return restored;
    }
}

