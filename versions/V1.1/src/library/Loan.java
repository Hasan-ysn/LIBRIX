package library;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Immutable loan information; a return creates a new completed value. */
public final class Loan {
    private static final ZoneId DEADLINE_ZONE = ZoneId.of("Asia/Beirut");
    private final int loanID;
    private final int memberID;
    private final int itemID;
    private final Instant borrowedAt;
    private final Instant returnedAt;
    private final String memberNameSnapshot;
    private final String itemTitleSnapshot;
    private final LocalDate dueDate;
    private final int loanPeriodDays;

    Loan(int loanID, int memberID, int itemID, Instant borrowedAt, Instant returnedAt,
            String memberNameSnapshot, String itemTitleSnapshot) {
        this(loanID, memberID, itemID, borrowedAt, returnedAt,
                memberNameSnapshot, itemTitleSnapshot, null, 0);
    }

    Loan(int loanID, int memberID, int itemID, Instant borrowedAt, Instant returnedAt,
            String memberNameSnapshot, String itemTitleSnapshot, LocalDate dueDate,
            int loanPeriodDays) {
        if (loanID <= 0 || memberID <= 0 || itemID <= 0 || borrowedAt == null
                || (returnedAt != null && returnedAt.isBefore(borrowedAt))) {
            throw new IllegalArgumentException("Invalid loan identity or timestamps.");
        }
        if (dueDate == null) {
            if (loanPeriodDays != 0) {
                throw new IllegalArgumentException("Unknown deadlines must have a zero period.");
            }
        } else if (loanPeriodDays < 1 || loanPeriodDays > 3650
                || !borrowedAt.atZone(DEADLINE_ZONE).toLocalDate().plusDays(loanPeriodDays).equals(dueDate)) {
            throw new IllegalArgumentException("Loan deadline does not match its borrowing date and period.");
        }
        this.loanID = loanID;
        this.memberID = memberID;
        this.itemID = itemID;
        this.borrowedAt = borrowedAt;
        this.returnedAt = returnedAt;
        this.memberNameSnapshot = memberNameSnapshot;
        this.itemTitleSnapshot = itemTitleSnapshot;
        this.dueDate = dueDate;
        this.loanPeriodDays = loanPeriodDays;
    }

    public int getLoanID() {
        return loanID;
    }

    public int getMemberID() {
        return memberID;
    }

    public int getItemID() {
        return itemID;
    }

    public Instant getBorrowedAt() {
        return borrowedAt;
    }

    public Instant getReturnedAt() {
        return returnedAt;
    }

    public String getMemberNameSnapshot() {
        return memberNameSnapshot;
    }

    public String getItemTitleSnapshot() {
        return itemTitleSnapshot;
    }

    public boolean isActive() {
        return returnedAt == null;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public int getLoanPeriodDays() {
        return loanPeriodDays;
    }

    public boolean hasDeadline() {
        return dueDate != null;
    }

    public ZoneId getDeadlineZone() {
        return hasDeadline() ? DEADLINE_ZONE : null;
    }

    public boolean isOverdue(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("An instant is required to check overdue status.");
        }
        return isActive() && hasDeadline()
                && now.atZone(DEADLINE_ZONE).toLocalDate().isAfter(dueDate);
    }

    static ZoneId deadlineZone() {
        return DEADLINE_ZONE;
    }

    Loan completedAt(Instant returnedAt) {
        return new Loan(loanID, memberID, itemID, borrowedAt, returnedAt,
                memberNameSnapshot, itemTitleSnapshot, dueDate, loanPeriodDays);
    }
}
