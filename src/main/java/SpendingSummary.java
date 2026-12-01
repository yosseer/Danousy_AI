import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable snapshot of income and expense totals for one month. */
public final class SpendingSummary {
    private final YearMonth period;
    private final BigDecimal totalIncome;
    private final BigDecimal totalExpenses;
    private final BigDecimal availableBalance;
    private final Map<Category, BigDecimal> categoryTotals;

    public SpendingSummary(YearMonth period, BigDecimal totalIncome, BigDecimal totalExpenses,
                           BigDecimal availableBalance, Map<Category, BigDecimal> categoryTotals) {
        this.period = period;
        this.totalIncome = Objects.requireNonNull(totalIncome, "totalIncome");
        this.totalExpenses = Objects.requireNonNull(totalExpenses, "totalExpenses");
        this.availableBalance = Objects.requireNonNull(availableBalance, "availableBalance");
        this.categoryTotals = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(categoryTotals, "categoryTotals")));
    }

    /** Compatibility constructor for existing exercises and tests. */
    public SpendingSummary(BigDecimal income, BigDecimal expenses, BigDecimal available,
                           Map<Category, BigDecimal> totals) {
        this(null, income, expenses, available, totals);
    }

    public BigDecimal getSpent(Category category) {
        return categoryTotals.getOrDefault(category, BigDecimal.ZERO);
    }

    public YearMonth getPeriod() { return period; }
    public BigDecimal getTotalIncome() { return totalIncome; }
    public BigDecimal getTotalExpenses() { return totalExpenses; }
    /** Monthly income minus expenses, NOT the actual account balance. */
    public BigDecimal getAvailableBalance() { return availableBalance; }
    public Map<Category, BigDecimal> getCategoryTotals() { return categoryTotals; }
}
