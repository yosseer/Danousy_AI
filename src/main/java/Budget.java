import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Objects;

/** A user-defined spending limit for ONE category in ONE calendar month. */
public final class Budget {
    private final int id;
    private final Category category;
    private final BigDecimal limit;
    private final YearMonth period;

    public Budget(int id, Category category, BigDecimal limit, YearMonth period) {
        if (id <= 0) throw new IllegalArgumentException("Budget ID must be positive");
        this.category = Objects.requireNonNull(category, "category");
        this.period = Objects.requireNonNull(period, "period");
        if (limit == null || limit.signum() <= 0)
            throw new IllegalArgumentException("Budget limit must be greater than zero");
        this.limit = limit.setScale(2, RoundingMode.HALF_UP);
        this.id = id;
    }

    public BigDecimal getRemaining(BigDecimal spent) {
        return limit.subtract(Objects.requireNonNull(spent, "spent"));
    }

    /** May be greater than 100% when the budget is exceeded. */
    public BigDecimal getUsagePercentage(BigDecimal spent) {
        return Objects.requireNonNull(spent, "spent").multiply(BigDecimal.valueOf(100))
                .divide(limit, 2, RoundingMode.HALF_UP);
    }

    public int getId() { return id; }
    public Category getCategory() { return category; }
    public BigDecimal getLimit() { return limit; }
    public YearMonth getPeriod() { return period; }
}
