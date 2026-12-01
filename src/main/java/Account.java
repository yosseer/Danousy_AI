import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** In-memory account ledger with exact monetary arithmetic. */
public class Account {
    private final int id;
    private final String name;
    private BigDecimal balance;
    private final List<Transaction> transactions = new ArrayList<>();

    public Account(int id, String name, BigDecimal initialBalance) {
        if (id <= 0 || name == null || name.isBlank())
            throw new IllegalArgumentException("Account requires an ID and name");
        this.id = id;
        this.name = name.trim();
        this.balance = Objects.requireNonNull(initialBalance, "initial balance")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public void addTransaction(Transaction t) {
        Objects.requireNonNull(t, "transaction");
        if (transactions.stream().anyMatch(old -> old.getId() == t.getId()))
            throw new IllegalArgumentException("Duplicate transaction ID");
        transactions.add(t);
        balance = t.getType() == TransactionType.INCOME
                ? balance.add(t.getAmount()) : balance.subtract(t.getAmount());
    }

    public BigDecimal getBalance() { return balance; }
    public int getId() { return id; }
    public String getName() { return name; }
    public List<Transaction> getTransactions() { return Collections.unmodifiableList(transactions); }
    @Override public String toString() { return name; }
}
