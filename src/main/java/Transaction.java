import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/** A single, dated movement of money. Positive amounts; type determines direction. */
public class Transaction {
    private final int id;
    private final BigDecimal amount;
    private final LocalDate date;
    private final String description;
    private final TransactionType type;
    private Category category;

    public Transaction(int id, BigDecimal amount, LocalDate date,
                       String description, TransactionType type) {
        if (id <= 0 || amount == null || amount.signum() <= 0 || description == null || description.isBlank())
            throw new IllegalArgumentException("Transaction ID, positive amount and description are required");
        this.id = id;
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.date = Objects.requireNonNull(date, "date");
        this.description = description.trim();
        this.type = Objects.requireNonNull(type, "type");
    }

    public int getId() { return id; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getDate() { return date; }
    public String getDescription() { return description; }
    public TransactionType getType() { return type; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
}
