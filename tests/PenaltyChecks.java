package library;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public class PenaltyChecks {
    private static int checks;
    private static final ZoneId BEIRUT = ZoneId.of("Asia/Beirut");

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static Instant start(LocalDate date) {
        return date.atStartOfDay(BEIRUT).toInstant();
    }

    private static Loan active(LocalDate due) {
        return new Loan(1, 1, 1, start(due.minusDays(7)), null,
                "Reader", "Book", due, 7);
    }

    public static void main(String[] args) {
        LocalDate due = LocalDate.of(2026, 12, 8);
        Loan loan = active(due);
        check(LatePenalty.DAILY_RATE_LBP == 10_000L, "Daily rate");
        check(LatePenalty.MAX_AMOUNT_LBP == 100_000L, "Cap");
        check(LatePenalty.amountLbp(loan, start(due.minusDays(1))) == 0, "Before due date");
        check(LatePenalty.amountLbp(loan, start(due)) == 0, "Start of due date");
        check(LatePenalty.amountLbp(loan, start(due.plusDays(1)).minusNanos(1)) == 0, "Due date inclusive");
        check(LatePenalty.amountLbp(loan, start(due.plusDays(1))) == 10_000, "First late midnight");
        check(LatePenalty.amountLbp(loan, start(due.plusDays(2))) == 20_000, "Second calendar day");
        check(LatePenalty.amountLbp(loan, start(due.plusDays(9))) == 90_000, "Below cap");
        check(LatePenalty.amountLbp(loan, start(due.plusDays(10))) == 100_000, "At cap");
        check(LatePenalty.amountLbp(loan, start(due.plusYears(100))) == 100_000, "Above cap");
        Loan returned = loan.completedAt(start(due.plusDays(2)), 5);
        check(LatePenalty.amountLbp(returned, start(due.plusYears(1))) == 20_000, "Completed freezes amount");
        check(LatePenalty.amountLbp(returned, start(due.minusDays(1))) == 20_000, "Completed ignores supplied now");
        check(LatePenalty.amountLbp(returned, null) == 20_000, "Completed does not require now");
        check(LatePenalty.amountLbp(loan.completedAt(start(due)), Instant.now()) == 0, "On-time return");
        Loan legacy = new Loan(2, 1, 1, start(due.minusYears(1)), null, "Old", "Book");
        check(!legacy.hasDeadline() && LatePenalty.amountLbp(legacy, start(due)) == 0, "Legacy unknown deadline");
        check(LatePenalty.amountLbp(legacy, null) == 0, "Legacy never invents a charge");
        LocalDate dstDue = LocalDate.of(2026, 3, 28);
        Loan dst = active(dstDue);
        check(LatePenalty.amountLbp(dst, start(dstDue.plusDays(2))) == 20_000, "DST uses calendar days");
        LocalDate leapDue = LocalDate.of(2024, 2, 28);
        check(LatePenalty.amountLbp(active(leapDue), start(LocalDate.of(2024, 3, 1))) == 20_000, "Leap day counted");
        try { LatePenalty.amountLbp(loan, null); throw new AssertionError("Accepted missing active instant"); }
        catch (IllegalArgumentException expected) { checks++; }
        try { LatePenalty.amountLbp(null, Instant.now()); throw new AssertionError("Accepted missing loan"); }
        catch (IllegalArgumentException expected) { checks++; }
        System.out.println("PASS: " + checks + " penalty checks");
    }
}
