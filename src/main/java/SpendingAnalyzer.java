import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Exact BigDecimal totals; anomaly detection is delegated to an interchangeable strategy. */
public class SpendingAnalyzer {
    private final User user;
    private YearMonth period;
    private AnalysisStrategy strategy;
    private final AIService aiService;

    public SpendingAnalyzer(User user, YearMonth period, AnalysisStrategy strategy, AIService aiService) {
        this.user = Objects.requireNonNull(user);
        this.period = Objects.requireNonNull(period);
        this.strategy = Objects.requireNonNull(strategy);
        this.aiService = Objects.requireNonNull(aiService);
    }

    public void setPeriod(YearMonth period) { this.period = Objects.requireNonNull(period); }
    public YearMonth getPeriod() { return period; }
    public void setAnalysisStrategy(AnalysisStrategy strategy) { this.strategy = Objects.requireNonNull(strategy); }

    public SpendingSummary calculateSpending() {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        Map<Category, BigDecimal> byCategory = new LinkedHashMap<>();
        for (Account account : user.getAccounts()) {
            for (Transaction t : account.getTransactions()) {
                if (!YearMonth.from(t.getDate()).equals(period)) continue;
                if (t.getType() == TransactionType.INCOME) {
                    income = income.add(t.getAmount());
                } else {
                    expenses = expenses.add(t.getAmount());
                    if (t.getCategory() != null)
                        byCategory.merge(t.getCategory(), t.getAmount(), BigDecimal::add);
                }
            }
        }
        return new SpendingSummary(period, income, expenses, income.subtract(expenses), byCategory);
    }

    public List<Alert> detectAnomalies() { return strategy.detectAnomalies(calculateSpending()); }

    public String explainSpending() {
        SpendingSummary summary = calculateSpending();
        StringBuilder result = new StringBuilder(aiService.analyzeSpending(summary));
        for (Alert a : strategy.detectAnomalies(summary)) result.append("\n - ").append(a);
        return result.toString();
    }
}
