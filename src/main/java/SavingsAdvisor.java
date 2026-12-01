import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Coordinates deterministic savings plans, detected anomalies and interchangeable AI advice. */
public class SavingsAdvisor {
    private final AIService aiService;
    private final BigDecimal cutRate;
    private BigDecimal monthlySafetyReserve = BigDecimal.ZERO;
    private List<Alert> alerts = List.of();

    public SavingsAdvisor(AIService aiService, BigDecimal cutRate) {
        this.aiService = Objects.requireNonNull(aiService, "AI service");
        if (cutRate == null || cutRate.signum() < 0 || cutRate.compareTo(BigDecimal.ONE) > 0)
            throw new IllegalArgumentException("Reduction fraction must be between 0 and 1");
        this.cutRate = cutRate;
    }

    public SavingsAdvisor(AIService aiService) { this(aiService, new BigDecimal("0.20")); }

    /** Compatibility with older callers; no hidden six-month assumption is made. */
    @Deprecated
    public SavingsAdvisor(AIService aiService, int ignoredMonths, BigDecimal cutRate) {
        this(aiService, cutRate);
    }

    public void setMonthlySafetyReserve(BigDecimal reserve) {
        if (reserve == null || reserve.signum() < 0)
            throw new IllegalArgumentException("Reserve must be zero or positive");
        monthlySafetyReserve = reserve.setScale(2, RoundingMode.HALF_UP);
    }
    public BigDecimal getMonthlySafetyReserve() { return monthlySafetyReserve; }

    public void receiveAlerts(List<Alert> alerts) {
        this.alerts = List.copyOf(Objects.requireNonNull(alerts));
    }

    public SavingsPlan calculatePlan(FinancialGoal goal, SpendingSummary summary, LocalDate today) {
        return new SavingsPlan(goal, summary, today, monthlySafetyReserve);
    }

    public List<SavingSuggestion> generateAdvice(FinancialGoal goal, SpendingSummary summary) {
        return generateAdvice(goal, summary, LocalDate.now());
    }

    /** Date injection makes deadlines and monthly amounts exactly testable. */
    public List<SavingSuggestion> generateAdvice(FinancialGoal goal, SpendingSummary summary, LocalDate today) {
        SavingsPlan plan = calculatePlan(goal, summary, today);
        List<SavingSuggestion> out = new ArrayList<>();
        if (plan.isComplete()) {
            out.add(new SavingSuggestion("Goal '" + goal.getName() + "' is already reached.",
                    BigDecimal.ZERO, List.of()));
            return out;
        }
        if (!plan.hasDeadline()) {
            out.add(new SavingSuggestion("Set a deadline for '" + goal.getName()
                    + "' to calculate a monthly savings target. No deadline is assumed.",
                    BigDecimal.ZERO, List.of()));
            return out;
        }
        if (plan.isOverdue()) {
            out.add(new SavingSuggestion("The deadline for '" + goal.getName()
                    + "' has passed. Extend the deadline to receive a new plan.",
                    BigDecimal.ZERO, List.of()));
            return out;
        }

        out.add(new SavingSuggestion(String.format(
                "To reach '%s' by %s (%d days left), aim for %s TND/month over %d monthly "
                + "contribution period(s). Estimated potential surplus after %s TND "
                + "reserved for other commitments: %s TND/month. This is a projection from recorded "
                + "transactions, NOT guaranteed money available to save.",
                goal.getName(), goal.getDeadline(), plan.getDaysRemaining(), plan.getMonthlyNeeded(),
                plan.getMonthsRemaining(), plan.getMonthlyReserve(), plan.getEstimatedMonthlySurplus()),
                BigDecimal.ZERO, List.of()));

        if (plan.usesOlderFinancialMonth()) {
            out.add(new SavingSuggestion("The spending summary comes from " + summary.getPeriod()
                    + ", not the current month. Update recent income, expenses and bills "
                    + "before relying on this projection.", BigDecimal.ZERO, List.of()));
        }

        BigDecimal gap = plan.getShortfall();
        if (summary.getTotalIncome().signum() <= 0) {
            out.add(new SavingSuggestion("No income is recorded for this month. Add your income "
                    + "and outstanding bills before judging savings affordability.", BigDecimal.ZERO, List.of()));
        } else if (gap.signum() == 0) {
            out.add(new SavingSuggestion("The target may be feasible from the recorded monthly "
                    + "cash flow, if no further bills are due. Review your actual account balance "
                    + "and other savings goals before transferring anything.", BigDecimal.ZERO, List.of()));
        } else {
            out.add(new SavingSuggestion("Recorded cash flow falls short of the monthly target by "
                    + gap + " TND after your safety reserve. Consider extending the deadline "
                    + "or reducing discretionary expenses.", BigDecimal.ZERO, List.of()));

            List<Map.Entry<Category, BigDecimal>> ranked = new ArrayList<>(summary.getCategoryTotals().entrySet());
            ranked.sort(Map.Entry.<Category, BigDecimal>comparingByValue(Comparator.reverseOrder())
                    .thenComparing(e -> e.getKey().getName()));
            BigDecimal left = gap;
            for (int i = 0; i < Math.min(3, ranked.size()) && left.signum() > 0; i++) {
                Category cat = ranked.get(i).getKey();
                BigDecimal spent = ranked.get(i).getValue();
                BigDecimal potential = spent.multiply(cutRate).setScale(2, RoundingMode.HALF_UP).min(left);
                if (potential.signum() <= 0) continue;
                out.add(new SavingSuggestion("Consider reducing " + cat.getName() + " spending "
                        + "(recorded: " + spent + " TND); potential, not automatic savings.",
                        potential, alertsAbout(cat)));
                left = left.subtract(potential);
            }
            if (left.signum() > 0) {
                out.add(new SavingSuggestion("Potential spending reductions do not cover the entire "
                        + "gap. Extend your goal deadline or revisit the target; remaining gap: " + left + " TND.",
                        BigDecimal.ZERO, List.of()));
            }
        }

        try {
            String explanation = aiService.generateAdvice(summary, goal, alerts, plan);
            if (explanation != null && !explanation.isBlank()) {
                out.add(new SavingSuggestion("AI advice: " + explanation,
                        BigDecimal.ZERO, List.of()));
            }
        } catch (RuntimeException ignored) {
            out.add(new SavingSuggestion("AI service unavailable; deterministic planning remains available.",
                    BigDecimal.ZERO, List.of()));
        }
        return out;
    }

    private List<Alert> alertsAbout(Category category) {
        List<Alert> related = new ArrayList<>();
        for (Alert a : alerts) {
            if (a.getMessage().toLowerCase(java.util.Locale.ROOT)
                    .contains(category.getName().toLowerCase(java.util.Locale.ROOT))) related.add(a);
        }
        return related;
    }
}
