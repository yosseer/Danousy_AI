import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Offline, rule-based implementation: used when the AI API is unavailable. */
public class FallbackAIService implements AIService {

    @Override
    public String analyzeSpending(SpendingSummary s) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Income: %s TND, expenses: %s TND, available balance: %s TND.",
                s.getTotalIncome(), s.getTotalExpenses(), s.getAvailableBalance()));
        Map.Entry<Category, BigDecimal> top = topCategory(s);
        if (top != null && s.getTotalExpenses().signum() > 0) {
            BigDecimal share = top.getValue().multiply(BigDecimal.valueOf(100))
                    .divide(s.getTotalExpenses(), 1, RoundingMode.HALF_UP);
            sb.append(String.format(" Your highest spending category is %s (%s TND, %s%% of expenses).",
                    top.getKey().getName(), top.getValue(), share));
        }
        return sb.toString();
    }

    @Override
    public String generateAdvice(SpendingSummary s, FinancialGoal goal) {
        BigDecimal remaining = goal.getTargetAmount().subtract(goal.getSavedAmount());
        StringBuilder sb = new StringBuilder(String.format(
                "Goal '%s' is %s%% complete; %s TND are still needed.",
                goal.getName(), goal.getProgress(), remaining.max(BigDecimal.ZERO)));
        Map.Entry<Category, BigDecimal> top = topCategory(s);
        if (top != null) {
            sb.append(" Start by reviewing your ").append(top.getKey().getName()).append(" expenses.");
        }
        return sb.toString();
    }

    @Override
    public String generateAdvice(SpendingSummary s, FinancialGoal goal, java.util.List<Alert> alerts) {
        String result = generateAdvice(s, goal);
        if (alerts != null && !alerts.isEmpty()) {
            result += " Detected issue: " + alerts.get(0).getMessage();
        }
        return result;
    }

    /** No AI available: returns "Unknown" so the caller falls back to its own strategy. */
    @Override
    public String generateAdvice(SpendingSummary summary, FinancialGoal goal,
                                 java.util.List<Alert> alerts, SavingsPlan plan) {
        String advice = generateAdvice(summary, goal, alerts);
        if (plan != null && plan.isReady()) {
            advice += " Deadline " + goal.getDeadline() + ": " + plan.getMonthlyNeeded()
                    + " TND/month is the calculated target. Estimated surplus after your "
                    + "reserved commitments: " + plan.getEstimatedMonthlySurplus()
                    + " TND/month, not confirmed spare cash. Review unpaid bills before saving.";
        }
        return advice;
    }

    @Override
    public String suggestCategory(String description) {
        return "Unknown";
    }

    private Map.Entry<Category, BigDecimal> topCategory(SpendingSummary s) {
        return s.getCategoryTotals().entrySet().stream()
                .max(Map.Entry.comparingByValue()).orElse(null);
    }
}
