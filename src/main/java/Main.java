import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.application.Application;

public class Main {
    static final YearMonth NOV = YearMonth.of(2026, 11);
    static int ids = 1;

    static final Category DINING = new Category(1, "Dining");
    static final Category GROCERIES = new Category(2, "Groceries");
    static final Category TRANSPORT = new Category(3, "Transport");
    static final Category ENTERTAINMENT = new Category(4, "Entertainment");
    static final Category OTHER = new Category(5, "Other");
    static final List<Category> ALL = List.of(DINING, GROCERIES, TRANSPORT, ENTERTAINMENT, OTHER);

    static Transaction expense(String description, String amount, int day) {
        return new Transaction(ids++, new BigDecimal(amount), LocalDate.of(2026, 11, day),
                description, TransactionType.EXPENSE);
    }

    static Transaction income(String description, String amount) {
        return new Transaction(ids++, new BigDecimal(amount), LocalDate.of(2026, 11, 1),
                description, TransactionType.INCOME);
    }

    static KeywordCategorization keywordStrategy() {
        Map<String, Category> k = new LinkedHashMap<>();
        k.put("restaurant", DINING);  k.put("pizza", DINING);  k.put("cafe", DINING);
        k.put("carrefour", GROCERIES); k.put("market", GROCERIES);
        k.put("taxi", TRANSPORT);     k.put("bolt", TRANSPORT);
        k.put("cinema", ENTERTAINMENT); k.put("concert", ENTERTAINMENT);
        return new KeywordCategorization(k, OTHER);
    }

    static AIService aiService() {
        AIService ai = AIServiceFactory.create();
        System.out.println("(AI provider: " + AIServiceFactory.providerName() + "; offline fallback available)");
        return ai;
    }

    static void banner(String title) {
        System.out.println("\n==================================================");
        System.out.println(title);
        System.out.println("==================================================");
    }

    /** Builds a user + account + manager wired with the chosen strategies. */
    static FinanceManager setup(User user, Account account, AnalysisStrategy analysis,
                                AIService ai, CategorizationStrategy categorization) {
        SpendingAnalyzer analyzer = new SpendingAnalyzer(user, NOV, analysis, ai);
        SavingsAdvisor advisor = new SavingsAdvisor(ai);
        return new FinanceManager(user, account, analyzer, advisor, categorization);
    }

    public static void main(String[] args) {
        if (args.length == 0 || !"--demo".equals(args[0])) {
            Application.launch(FinanceDashboard.class, args);
            return;
        }
        AIService ai = aiService();
        scenario1(ai);
        scenario2(ai);
        scenario3(ai);
        scenario4(ai);
    }

    // ---- Scenario 1: monthly dining budget exceeded -> alert + explanation + suggestion
    static void scenario1(AIService ai) {
        banner("Scenario 1: Dining budget exceeded");
        User user = new User(1, "Leila", "leila@example.com");
        Account account = new Account(1, "Main account", new BigDecimal("0.00"));
        user.addAccount(account);
        Budget dining = new Budget(1, DINING, new BigDecimal("200.00"), NOV);

        FinanceManager fm = setup(user, account,
                new ThresholdAnalysis(List.of(dining), new BigDecimal("80")), ai, keywordStrategy());
        fm.createBudget(dining);

        fm.recordTransaction(income("Salary", "2500"));
        fm.recordTransaction(expense("Pizza restaurant", "70", 3));
        fm.recordTransaction(expense("Restaurant Lac", "85", 8));
        fm.recordTransaction(expense("Cafe Marsa", "45", 12));
        fm.recordTransaction(expense("Sushi restaurant", "60", 18));

        System.out.println("Budget: Dining " + dining.getLimit() + " TND");
        System.out.println("Spent on Dining: " + fm.getSummary().getCategoryTotals().get(DINING) + " TND");
        System.out.println("\nAlerts:");
        fm.getAnalyzer().detectAnomalies().forEach(a -> System.out.println("  " + a));
        System.out.println("\nExplanation:\n" + fm.getAnalyzer().explainSpending());
    }

    // ---- Scenario 2: unusual spending, two alternative analysis strategies on the same data
    static void scenario2(AIService ai) {
        banner("Scenario 2: Unusual spending - two analysis strategies");
        User user = new User(2, "Sami", "sami@example.com");
        Account account = new Account(2, "Main account", new BigDecimal("0.00"));
        user.addAccount(account);
        Budget ent = new Budget(2, ENTERTAINMENT, new BigDecimal("200.00"), NOV);

        FinanceManager fm = setup(user, account,
                new ThresholdAnalysis(List.of(ent), new BigDecimal("80")), ai, keywordStrategy());
        fm.recordTransaction(income("Salary", "2500"));
        fm.recordTransaction(expense("Carrefour Market", "150", 4));
        fm.recordTransaction(expense("Taxi", "60", 6));
        fm.recordTransaction(expense("Cafe", "40", 9));
        fm.recordTransaction(expense("Concert tickets", "300", 15));

        SpendingAnalyzer byThreshold = new SpendingAnalyzer(user, NOV,
                new ThresholdAnalysis(List.of(ent), new BigDecimal("80")), ai);
        SpendingAnalyzer byAverage = new SpendingAnalyzer(user, NOV, new AverageSpendingAnalysis(), ai);

        System.out.println("Strategy 1 - ThresholdAnalysis (fixed budget limit):");
        byThreshold.detectAnomalies().forEach(a -> System.out.println("  " + a));
        System.out.println("Strategy 2 - AverageSpendingAnalysis (compared with the average category):");
        byAverage.detectAnomalies().forEach(a -> System.out.println("  " + a));
    }

    // ---- Scenario 3: savings goal -> advisor suggests cuts, linked to alerts
    static void scenario3(AIService ai) {
        banner("Scenario 3: Savings goal and suggestions");
        User user = new User(3, "Nour", "nour@example.com");
        Account account = new Account(3, "Main account", new BigDecimal("0.00"));
        user.addAccount(account);
        Budget dining = new Budget(3, DINING, new BigDecimal("500.00"), NOV);
        FinancialGoal laptop = new FinancialGoal(1, "Laptop", new BigDecimal("3600"),
                new BigDecimal("600"), LocalDate.now().plusMonths(6)); // explicit demo deadline

        FinanceManager fm = setup(user, account,
                new ThresholdAnalysis(List.of(dining), new BigDecimal("80")), ai, keywordStrategy());
        fm.createGoal(laptop);
        fm.recordTransaction(income("Salary", "2400"));
        fm.recordTransaction(expense("Carrefour Market", "700", 5));
        fm.recordTransaction(expense("Restaurant", "650", 10));
        fm.recordTransaction(expense("Concert tickets", "450", 14));
        fm.recordTransaction(expense("Taxi", "300", 20));

        SpendingSummary summary = fm.getSummary();
        System.out.println("Income " + summary.getTotalIncome() + " | expenses " + summary.getTotalExpenses()
                + " | available " + summary.getAvailableBalance() + " TND");
        System.out.println("Goal: " + laptop.getName() + ", progress " + laptop.getProgress() + "%");

        List<Alert> alerts = fm.getAnalyzer().detectAnomalies();
        fm.getAdvisor().receiveAlerts(alerts);
        System.out.println("\nSuggestions:");
        for (SavingSuggestion s : fm.getAdvisor().generateAdvice(laptop, summary)) {
            System.out.println("  - " + s);
            s.getAddressedAlerts().forEach(a -> System.out.println("      (addresses alert: " + a + ")"));
        }
    }

    // ---- Scenario 4: alternative categorization strategies
    static void scenario4(AIService ai) {
        banner("Scenario 4: Alternative categorization strategies");
        CategorizationStrategy keyword = keywordStrategy();
        CategorizationStrategy manual = new ManualCategorization();
        CategorizationStrategy withAi = new AICategorization(ai, ALL, keyword);

        String[] descriptions = {"Pizza Hut Lac 2", "Carrefour Market", "Bolt ride", "Gym membership"};
        System.out.printf("%-20s %-12s %-12s %-12s%n", "Description", "Keyword", "Manual*", "AI+fallback");
        for (String d : descriptions) {
            Transaction t = expense(d, "10", 1);
            t.setCategory(d.startsWith("Gym") ? OTHER : null);   // *manual keeps what the user chose
            System.out.printf("%-20s %-12s %-12s %-12s%n", d,
                    keyword.categorize(t), manual.categorize(t), withAi.categorize(t));
        }
        System.out.println("* Manual returns the category the user already set (null = none chosen).");
    }
}
