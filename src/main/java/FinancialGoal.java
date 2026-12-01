import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** A savings target with an explicit, user-controlled deadline and recorded contributions. */
public class FinancialGoal {
    private final int id;
    private final String name;
    private final BigDecimal targetAmount;
    private BigDecimal savedAmount;
    private LocalDate deadline; // null only for imported/legacy goals; never assume six months

    public FinancialGoal(int id, String name, BigDecimal targetAmount,
                         BigDecimal savedAmount, LocalDate deadline) {
        if (id <= 0 || name == null || name.isBlank())
            throw new IllegalArgumentException("A goal needs a positive ID and a name");
        if (targetAmount == null || targetAmount.signum() <= 0 ||
                savedAmount == null || savedAmount.signum() < 0)
            throw new IllegalArgumentException("Target must be positive and savings nonnegative");
        if (deadline != null && !deadline.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("The goal deadline must be after today");
        this.id = id;
        this.name = name.trim();
        this.targetAmount = targetAmount.setScale(2, RoundingMode.HALF_UP);
        this.savedAmount = savedAmount.setScale(2, RoundingMode.HALF_UP);
        this.deadline = deadline;
    }

    /** Compatibility for old data: NO deadline, so no arbitrary monthly plan is calculated. */
    @Deprecated
    public FinancialGoal(int id, String name, BigDecimal targetAmount, BigDecimal savedAmount) {
        this(id, name, targetAmount, savedAmount, null);
    }

    /** A goal can be extended, but not shortened by this method. */
    public void extendDeadline(LocalDate newDeadline) {
        Objects.requireNonNull(newDeadline, "new deadline");
        if (!newDeadline.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("New deadline must be in the future");
        if (deadline != null && !newDeadline.isAfter(deadline))
            throw new IllegalArgumentException("Extension must be later than the existing deadline");
        deadline = newDeadline;
    }

    public void addSavings(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0)
            throw new IllegalArgumentException("Savings contribution must be positive");
        savedAmount = savedAmount.add(amount).setScale(2, RoundingMode.HALF_UP);
    }

    /** Savings are recorded only when explicitly contributed, never from unspent budgets. */
    public BigDecimal getRemainingAmount() {
        return targetAmount.subtract(savedAmount).max(BigDecimal.ZERO);
    }

    public BigDecimal getProgress() {
        return savedAmount.multiply(BigDecimal.valueOf(100))
                .divide(targetAmount, 2, RoundingMode.HALF_UP).min(BigDecimal.valueOf(100));
    }

    /** Approximate monthly deposit opportunities (one for a current-month deadline). */
    public long getMonthsRemaining(LocalDate fromDate) {
        Objects.requireNonNull(fromDate, "from date");
        if (deadline == null || !deadline.isAfter(fromDate)) return 0;
        return Math.max(1, ChronoUnit.MONTHS.between(
                java.time.YearMonth.from(fromDate), java.time.YearMonth.from(deadline)));
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public BigDecimal getSavedAmount() { return savedAmount; }
    public LocalDate getDeadline() { return deadline; }
}
