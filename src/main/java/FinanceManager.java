/** Entry point (facade): coordinates categorization, storage, analysis and advice. */
public class FinanceManager {
    private final User user;
    private final Account account;
    private final SpendingAnalyzer analyzer;
    private final SavingsAdvisor advisor;
    private final CategorizationStrategy categorizationStrategy;

    public FinanceManager(User user, Account account, SpendingAnalyzer analyzer,
                          SavingsAdvisor advisor, CategorizationStrategy categorizationStrategy) {
        this.user = user;
        this.account = account;
        this.analyzer = analyzer;
        this.advisor = advisor;
        this.categorizationStrategy = categorizationStrategy;
    }

    public void recordTransaction(Transaction t) { recordTransaction(account, t); }

    /** Record on any account owned by the user, while preserving manual category selections. */
    public void recordTransaction(Account destination, Transaction t) {
        if (!user.getAccounts().contains(destination))
            throw new IllegalArgumentException("Account does not belong to this user");
        if (t.getCategory() == null) t.setCategory(categorizationStrategy.categorize(t));
        destination.addTransaction(t);
    }

    public void createBudget(Budget budget) { user.saveBudget(budget); }

    public void createGoal(FinancialGoal goal) { user.addGoal(goal); }

    public SpendingSummary getSummary() { return analyzer.calculateSpending(); }

    public SpendingAnalyzer getAnalyzer() { return analyzer; }

    public SavingsAdvisor getAdvisor() { return advisor; }
}
