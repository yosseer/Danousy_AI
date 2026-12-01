import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Configurable budget rule: warning at N% and HIGH once the limit is exceeded. */
public class ThresholdAnalysis implements AnalysisStrategy {
    private final Supplier<List<Budget>> budgetSource;
    private BigDecimal warningPercent;

    public ThresholdAnalysis(List<Budget> budgets, BigDecimal warningPercent) {
        this(() -> budgets, warningPercent);
    }

    /** Supplier means budget edits are reflected immediately, without rebuilding the analyzer. */
    public ThresholdAnalysis(Supplier<List<Budget>> budgetSource, BigDecimal warningPercent) {
        this.budgetSource = Objects.requireNonNull(budgetSource);
        setWarningPercent(warningPercent);
    }

    public void setWarningPercent(BigDecimal percent) {
        if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0
                || percent.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException("Warning threshold must be between 0 and 100 percent");
        this.warningPercent = percent;
    }
    public BigDecimal getWarningPercent() { return warningPercent; }

    @Override
    public List<Alert> detectAnomalies(SpendingSummary summary) {
        Objects.requireNonNull(summary);
        List<Alert> alerts = new ArrayList<>();
        for (Budget b : budgetSource.get()) {
            // A monthly summary must NEVER be compared against another month's budget.
            if (summary.getPeriod() != null && !summary.getPeriod().equals(b.getPeriod())) continue;
            BigDecimal spent = summary.getSpent(b.getCategory());
            BigDecimal percent = b.getUsagePercentage(spent);
            String category = b.getCategory().getName();
            if (spent.compareTo(b.getLimit()) > 0) {
                alerts.add(new Alert(String.format(
                        "%s budget exceeded: %s TND spent of %s TND (%s%%), %s TND over. Consider reviewing your %s expenses.",
                        category, spent, b.getLimit(), percent, spent.subtract(b.getLimit()), category), AlertSeverity.HIGH));
            } else if (percent.compareTo(warningPercent) >= 0) {
                alerts.add(new Alert(String.format(
                        "%s budget at %s%% (%s TND of %s TND): close to the limit.",
                        category, percent, spent, b.getLimit()), AlertSeverity.WARNING));
            }
        }
        return alerts;
    }
}
