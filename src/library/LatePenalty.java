package library;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Derived late-return amount; this utility does not collect or record payments. */
public final class LatePenalty {
    public static final long DAILY_RATE_LBP = 10_000L;
    public static final long MAX_AMOUNT_LBP = 100_000L;

    private LatePenalty() { }

    public static long amountLbp(Loan loan, Instant now) {
        if (loan == null) {
            throw new IllegalArgumentException("A loan is required to calculate a penalty.");
        }
        if (!loan.hasDeadline()) {
            return 0;
        }
        Instant assessedAt = loan.isActive() ? now : loan.getReturnedAt();
        if (assessedAt == null) {
            throw new IllegalArgumentException("An assessment instant is required for an active loan.");
        }
        LocalDate assessedDate = assessedAt.atZone(loan.getDeadlineZone()).toLocalDate();
        long lateDays = ChronoUnit.DAYS.between(loan.getDueDate(), assessedDate);
        if (lateDays <= 0) {
            return 0;
        }
        // Cap the day count first, so multiplication cannot overflow.
        return Math.min(lateDays, MAX_AMOUNT_LBP / DAILY_RATE_LBP) * DAILY_RATE_LBP;
    }
}
