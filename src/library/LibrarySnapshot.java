package library;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Detached immutable storage data; no live arrays or objects are exposed.
final class LibrarySnapshot {
    static final int MAX_CAPACITY = 100000;
    static final int MAX_LOANS = 100000;

    final int schemaVersion;
    final int itemCapacity;
    final int memberCapacity;
    final int nextMemberID;
    final int nextItemID;
    final int nextLoanID;
    final int loanPeriodDays;
    final List<MemberData> members;
    final List<ItemData> items;
    final List<Loan> loans;

    LibrarySnapshot(int itemCapacity, int memberCapacity, int nextMemberID,
            int nextItemID, int nextLoanID, int loanPeriodDays, List<MemberData> members, List<ItemData> items,
            List<Loan> loans) {
        this(6, itemCapacity, memberCapacity, nextMemberID, nextItemID, nextLoanID, loanPeriodDays, members, items, loans);
    }

    LibrarySnapshot(int schemaVersion, int itemCapacity, int memberCapacity, int nextMemberID,
            int nextItemID, int nextLoanID, int loanPeriodDays, List<MemberData> members, List<ItemData> items,
            List<Loan> loans) {
        this.schemaVersion = schemaVersion;
        this.itemCapacity = itemCapacity;
        this.memberCapacity = memberCapacity;
        this.nextMemberID = nextMemberID;
        this.nextItemID = nextItemID;
        this.nextLoanID = nextLoanID;
        this.loanPeriodDays = loanPeriodDays;
        this.members = List.copyOf(members);
        this.items = List.copyOf(items);
        this.loans = List.copyOf(loans);
    }

    void validate() throws IOException {
        validate(true);
    }

    void validate(boolean requireLoanConsistency) throws IOException {
        if (schemaVersion < 1 || schemaVersion > 6) {
            throw new IOException("Unknown snapshot schema version.");
        }
        if (loanPeriodDays < 1 || loanPeriodDays > 3650) {
            throw new IOException("Default loan period must be between 1 and 3650 days.");
        }
        if (itemCapacity < 0 || itemCapacity > MAX_CAPACITY
                || memberCapacity < 0 || memberCapacity > MAX_CAPACITY) {
            throw new IOException("Snapshot capacities must be between 0 and " + MAX_CAPACITY + ".");
        }
        if (items.size() > itemCapacity || members.size() > memberCapacity) {
            throw new IOException("Snapshot records exceed array capacity.");
        }
        if (nextMemberID <= 0 || nextItemID <= 0 || nextLoanID <= 0) {
            throw new IOException("Snapshot next-ID counters must be positive.");
        }
        Set<Integer> memberIDs = new HashSet<>();
        for (MemberData member : members) {
            validateID(member.id, nextMemberID, memberIDs);
            validateText(member.firstName);
            validateText(member.lastName);
        }
        Set<Integer> itemIDs = new HashSet<>();
        for (ItemData item : items) {
            validateID(item.id, nextItemID, itemIDs);
            if (!item.type.equals("base") && !item.type.equals("book")
                    && !item.type.equals("magazine")) {
                throw new IOException("Unsupported snapshot item type: " + item.type);
            }
            if (item.type.equals("base") && item.detail != null) {
                throw new IOException("Base items cannot have subtype data.");
            }
            validateText(item.title);
            validateText(item.detail);
            if (item.type.equals("book")) {
                if (item.category == null) {
                    throw new IOException("Book category must be a string, including an empty string.");
                }
                validateText(item.category);
            } else if (item.category != null) {
                throw new IOException("Only books can have categories.");
            }
        }
        if (loans.size() > MAX_LOANS || (schemaVersion == 1 && !loans.isEmpty())) {
            throw new IOException("Invalid loan history capacity or legacy loan data.");
        }
        Set<Integer> loanIDs = new HashSet<>();
        Set<Integer> activeItemIDs = new HashSet<>();
        Map<Integer, ItemData> currentItems = new HashMap<>();
        for (ItemData item : items) {
            currentItems.put(item.id, item);
        }
        for (Loan loan : loans) {
            ItemData ratedItem = currentItems.get(loan.getItemID());
            if (loan.getRating() < 0 || loan.getRating() > 5
                    || (loan.getRating() != 0 && (loan.isActive()
                    || (ratedItem != null && !ratedItem.type.equals("book"))))) {
                throw new IOException("Invalid book loan rating.");
            }
            validateID(loan.getLoanID(), nextLoanID, loanIDs);
            if (loan.getMemberID() <= 0 || loan.getMemberID() >= nextMemberID
                    || loan.getItemID() <= 0 || loan.getItemID() >= nextItemID) {
                throw new IOException("Loan references exceed allocated member or item identities.");
            }
            if ((schemaVersion < 4 || loan.isActive())
                    && (!memberIDs.contains(loan.getMemberID()) || !currentItems.containsKey(loan.getItemID()))) {
                throw new IOException("Loan history references a missing member or item.");
            }
            if (loan.getBorrowedAt() == null || (loan.getReturnedAt() != null
                    && loan.getReturnedAt().isBefore(loan.getBorrowedAt()))) {
                throw new IOException("Invalid loan timestamp order.");
            }
            validateText(loan.getMemberNameSnapshot());
            validateText(loan.getItemTitleSnapshot());
            if (loan.hasDeadline()) {
                try {
                    if (loan.getLoanPeriodDays() < 1 || loan.getLoanPeriodDays() > 3650
                            || !loan.getBorrowedAt().atZone(Loan.deadlineZone()).toLocalDate()
                                    .plusDays(loan.getLoanPeriodDays()).equals(loan.getDueDate())) {
                        throw new IOException("Loan deadline is inconsistent with borrowing date and period.");
                    }
                } catch (java.time.DateTimeException | ArithmeticException exception) {
                    throw new IOException("Loan deadline is outside the supported date range.", exception);
                }
            } else if (loan.getLoanPeriodDays() != 0) {
                throw new IOException("Unknown deadlines require zero loan period.");
            }
            if (loan.isActive() && !activeItemIDs.add(loan.getItemID())) {
                throw new IOException("Multiple active loans reference the same item.");
            }
        }
        if (requireLoanConsistency || schemaVersion >= 2) {
            for (ItemData item : items) {
                if (item.available == activeItemIDs.contains(item.id)) {
                    if (schemaVersion == 1) {
                        throw new IOException("Schema 1 contains an unavailable item without a recorded borrower.");
                    }
                    throw new IOException("Item availability disagrees with active loan history.");
                }
            }
        }
    }

    private static void validateID(int id, int nextID, Set<Integer> seen) throws IOException {
        if (id <= 0 || id >= nextID || !seen.add(id)) {
            throw new IOException("Invalid, duplicate, or counter-inconsistent snapshot ID: " + id);
        }
    }

    // XML 1.0 cannot represent controls or unpaired UTF-16 surrogates.
    static void validateText(String value) throws IOException {
        if (value == null) {
            return;
        }
        for (int offset = 0; offset < value.length();) {
            int cp = value.codePointAt(offset);
            if (!(cp == 9 || cp == 10 || cp == 13 || (cp >= 0x20 && cp <= 0xD7FF)
                    || (cp >= 0xE000 && cp <= 0xFFFD)
                    || (cp >= 0x10000 && cp <= 0x10FFFF))) {
                throw new IOException("A string contains a character unsupported by XML 1.0.");
            }
            offset += Character.charCount(cp);
        }
    }

    static final class MemberData {
        final int id;
        final String firstName;
        final String lastName;

        MemberData(int id, String firstName, String lastName) {
            this.id = id;
            this.firstName = firstName;
            this.lastName = lastName;
        }
    }

    static final class ItemData {
        final int id;
        final String type;
        final String title;
        final boolean available;
        final String detail;
        final String category;

        ItemData(int id, String type, String title, boolean available, String detail, String category) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.available = available;
            this.detail = detail;
            this.category = category;
        }
    }
}
