package library.ui;

import java.time.Instant;
import java.util.Locale;
import library.LatePenalty;
import library.Loan;

/** Display formatting only; the shared domain helper owns the calculation. */
final class LateFeeView {
    private LateFeeView(){ }
    static String amount(Loan loan,Instant now){
        if(!loan.hasDeadline())return "Unknown (no due date)";
        return money(LatePenalty.amountLbp(loan,now))+(loan.isActive()?" (estimate)":"");
    }
    static String money(long amount){return String.format(Locale.ROOT,"%,d LBP",amount);}
    static String policy(){return "Late fees: "+money(LatePenalty.DAILY_RATE_LBP)+" per late Beirut calendar day, capped at "+money(LatePenalty.MAX_AMOUNT_LBP)+" per loan. Active fees are estimates; returned fees use the actual return date.";}
}
