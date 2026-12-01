import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Rules:
 *  1. A category is unusual when its total is more than `multiplier` times the average
 *     category total (needs at least two categories to compare).   -> WARNING
 *  2. Total expenses are higher than total income (income > 0).      -> HIGH
 */
public class AverageSpendingAnalysis implements AnalysisStrategy {
    private final BigDecimal multiplier;   // configurable, default 1.5

    public AverageSpendingAnalysis(BigDecimal multiplier) {
        if (multiplier == null || multiplier.signum() <= 0)
            throw new IllegalArgumentException("Average multiplier must be positive");
        this.multiplier = multiplier;
    }

    public AverageSpendingAnalysis() {
        this(new BigDecimal("1.5"));
    }

    @Override
    public List<Alert> detectAnomalies(SpendingSummary summary) {
        List<Alert> alerts = new ArrayList<>();
        Map<Category, BigDecimal> totals = summary.getCategoryTotals();

        if (totals.size() >= 2) {
            BigDecimal sum = totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal average = sum.divide(BigDecimal.valueOf(totals.size()), 2, RoundingMode.HALF_UP);
            BigDecimal limit = average.multiply(multiplier);

            if (average.signum() > 0) {
                totals.entrySet().stream()
                        .sorted(Map.Entry.<Category, BigDecimal>comparingByValue(Comparator.reverseOrder()))
                        .filter(e -> e.getValue().compareTo(limit) > 0)
                        .forEach(e -> alerts.add(new Alert(String.format(
                                "%s spending (%s TND) is %s times the average category spending (%s TND).",
                                e.getKey().getName(), e.getValue(),
                                e.getValue().divide(average, 2, RoundingMode.HALF_UP), average),
                                AlertSeverity.WARNING)));
            }
        }

        if (summary.getTotalIncome().signum() > 0
                && summary.getTotalExpenses().compareTo(summary.getTotalIncome()) > 0) {
            alerts.add(new Alert(String.format(
                    "Expenses (%s TND) are higher than income (%s TND).",
                    summary.getTotalExpenses(), summary.getTotalIncome()), AlertSeverity.HIGH));
        }
        return alerts;
    }
}
