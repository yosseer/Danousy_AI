import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Owns accounts, budgets, and savings goals. */
public class User {
    private final int id;
    private final String name;
    private final String email;
    private final List<Account> accounts = new ArrayList<>();
    private final List<Budget> budgets = new ArrayList<>();
    private final List<FinancialGoal> goals = new ArrayList<>();

    public User(int id, String name, String email) {
        if (id <= 0 || name == null || name.isBlank() || email == null || !email.contains("@"))
            throw new IllegalArgumentException("Valid ID, name, and email are required");
        this.id = id;
        this.name = name.trim();
        this.email = email.trim();
    }

    public void addAccount(Account account) {
        Objects.requireNonNull(account, "account");
        if (accounts.stream().anyMatch(a -> a.getId() == account.getId()))
            throw new IllegalArgumentException("Duplicate account ID");
        accounts.add(account);
    }

    /** Creates or updates the limit for a category/month; no hardcoded default budgets. */
    public void saveBudget(Budget budget) {
        Objects.requireNonNull(budget, "budget");
        budgets.removeIf(b -> b.getId() == budget.getId()
                || (b.getCategory().equals(budget.getCategory())
                && b.getPeriod().equals(budget.getPeriod())));
        budgets.add(budget);
    }

    public void addBudget(Budget budget) { saveBudget(budget); }

    public boolean removeBudget(Category category, YearMonth period) {
        return budgets.removeIf(b -> b.getCategory().equals(category) && b.getPeriod().equals(period));
    }

    public List<Budget> getBudgetsForPeriod(YearMonth period) {
        return budgets.stream().filter(b -> b.getPeriod().equals(period)).toList();
    }

    public Budget getBudget(Category category, YearMonth period) {
        return budgets.stream().filter(b -> b.getCategory().equals(category) && b.getPeriod().equals(period))
                .findFirst().orElse(null);
    }

    public void addGoal(FinancialGoal goal) {
        Objects.requireNonNull(goal, "goal");
        if (goals.stream().anyMatch(g -> g.getId() == goal.getId()))
            throw new IllegalArgumentException("Duplicate goal ID");
        goals.add(goal);
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public List<Account> getAccounts() { return Collections.unmodifiableList(accounts); }
    public List<Budget> getBudgets() { return Collections.unmodifiableList(budgets); }
    public List<FinancialGoal> getGoals() { return Collections.unmodifiableList(goals); }
}
