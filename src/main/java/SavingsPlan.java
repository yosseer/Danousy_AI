import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Immutable, deterministic savings projection: the LLM never calculates these numbers. */
public final class SavingsPlan {
    private final FinancialGoal goal;
    private final LocalDate asOf;
    private final BigDecimal monthlyReserve;
    private final BigDecimal estimatedMonthlySurplus;
    private final BigDecimal monthlyNeeded;
    private final long monthsRemaining;
    private final long daysRemaining;
    private final java.time.YearMonth sourceMonth;

    public SavingsPlan(FinancialGoal goal, SpendingSummary summary,
                       LocalDate asOf, BigDecimal monthlyReserve) {
        this.goal = Objects.requireNonNull(goal, "goal");
        Objects.requireNonNull(summary, "summary");
        this.asOf = Objects.requireNonNull(asOf, "asOf");
        this.sourceMonth = summary.getPeriod();
        if (monthlyReserve == null || monthlyReserve.signum() < 0)
            throw new IllegalArgumentException("Monthly safety reserve cannot be negative");
        this.monthlyReserve = monthlyReserve.setScale(2, RoundingMode.HALF_UP);
        // Recorded income - recorded expenses - user-entered reserve is a projection, NOT cash on hand.
        this.estimatedMonthlySurplus = summary.getAvailableBalance()
                .subtract(this.monthlyReserve).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        this.monthsRemaining = goal.getMonthsRemaining(asOf);
        this.daysRemaining = goal.getDeadline() == null ? -1 :
                ChronoUnit.DAYS.between(asOf, goal.getDeadline());
        this.monthlyNeeded = monthsRemaining == 0 ? BigDecimal.ZERO :
                goal.getRemainingAmount().divide(BigDecimal.valueOf(monthsRemaining), 2, RoundingMode.UP);
    }

    public boolean hasDeadline() { return goal.getDeadline() != null; }
    public boolean isOverdue() { return hasDeadline() && daysRemaining <= 0; }
    public boolean isComplete() { return goal.getRemainingAmount().signum() == 0; }
    public boolean isReady() { return hasDeadline() && !isOverdue() && !isComplete(); }
    public boolean usesOlderFinancialMonth() {
        return sourceMonth != null && !sourceMonth.equals(java.time.YearMonth.from(asOf));
    }
    public BigDecimal getShortfall() {
        return monthlyNeeded.subtract(estimatedMonthlySurplus).max(BigDecimal.ZERO);
    }
    public BigDecimal getEstimatedMonthlySurplus() { return estimatedMonthlySurplus; }
    public BigDecimal getMonthlyNeeded() { return monthlyNeeded; }
    public BigDecimal getMonthlyReserve() { return monthlyReserve; }
    public long getMonthsRemaining() { return monthsRemaining; }
    public long getDaysRemaining() { return daysRemaining; }
    public LocalDate getAsOf() { return asOf; }
    public FinancialGoal getGoal() { return goal; }

    public String forAI() {
        return "User deadline=" + (hasDeadline() ? goal.getDeadline() : "not set")
                + "; days until deadline=" + daysRemaining
                + "; recorded financial summary month="
                + (sourceMonth == null ? "unspecified" : sourceMonth)
                + "; monthly contribution opportunities=" + monthsRemaining
                + "; Java-calculated amount needed/month=" + monthlyNeeded + " TND"
                + "; user reserve for other bills/commitments=" + monthlyReserve + " TND"
                + "; estimated surplus AFTER recorded expenses and reserve="
                + estimatedMonthlySurplus + " TND. This is NOT verified available cash. "
                + "Do not recommend immediately transferring all income-minus-expenses. "
                + "Do not promise the goal is achievable or assume unrecorded bills are zero. ";
    }
}
