import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertsAndAdviceTest {
    private static final YearMonth NOV = YearMonth.of(2026, 11);
    private final Category dining = new Category(1, "Dining");
    private final Category groceries = new Category(2, "Groceries");
    private final Category transport = new Category(3, "Transport");
    private final Category entertainment = new Category(4, "Entertainment");
    private final Category other = new Category(5, "Other");
    private int ids;

    @BeforeEach
    void setUp() { ids = 1; }

    private SpendingSummary summary(String income, String expenses, Map<Category, BigDecimal> totals) {
        BigDecimal i = new BigDecimal(income), e = new BigDecimal(expenses);
        return new SpendingSummary(i, e, i.subtract(e), totals);
    }

    private Map<Category, BigDecimal> totals(Object... pairs) {
        Map<Category, BigDecimal> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((Category) pairs[i], new BigDecimal((String) pairs[i + 1]));
        return m;
    }

    private Transaction expense(String d, String amount) {
        return new Transaction(ids++, new BigDecimal(amount), LocalDate.of(2026, 11, 5), d, TransactionType.EXPENSE);
    }

    private List<Alert> threshold(String limit, String spent) {
        Budget b = new Budget(1, dining, new BigDecimal(limit), NOV);
        return new ThresholdAnalysis(List.of(b), new BigDecimal("80"))
                .detectAnomalies(summary("2500", spent, totals(dining, spent)));
    }

    // ---------- alerts: ThresholdAnalysis ----------
    @Test
    void thresholdExceededRaisesHighAlertWithExplanation() {
        List<Alert> alerts = threshold("200.00", "260.00");
        assertEquals(1, alerts.size());
        assertEquals(AlertSeverity.HIGH, alerts.get(0).getSeverity());
        assertTrue(alerts.get(0).getMessage().contains("exceeded"));
        assertTrue(alerts.get(0).getMessage().contains("60.00"));
        assertTrue(alerts.get(0).getMessage().contains("reviewing"));
    }

    @Test
    void thresholdExactlyAtLimitIsOnlyAWarning() {
        List<Alert> alerts = threshold("200.00", "200.00");
        assertEquals(1, alerts.size());
        assertEquals(AlertSeverity.WARNING, alerts.get(0).getSeverity());
    }

    @Test
    void thresholdBelowWarningLevelGivesNoAlert() {
        assertTrue(threshold("200.00", "100.00").isEmpty());
    }

    @Test
    void thresholdIgnoresCategoryWithoutSpending() {
        Budget b = new Budget(1, dining, new BigDecimal("200.00"), NOV);
        List<Alert> alerts = new ThresholdAnalysis(List.of(b), new BigDecimal("80"))
                .detectAnomalies(summary("2500", "50", totals(groceries, "50")));
        assertTrue(alerts.isEmpty());
    }

    // ---------- alerts: AverageSpendingAnalysis ----------
    @Test
    void averageAnalysisFlagsOnlyTheOutlierCategory() {
        SpendingSummary s = summary("2500", "550",
                totals(groceries, "150", transport, "60", dining, "40", entertainment, "300"));
        List<Alert> alerts = new AverageSpendingAnalysis().detectAnomalies(s);
        assertEquals(1, alerts.size());
        assertTrue(alerts.get(0).getMessage().startsWith("Entertainment"));
    }

    @Test
    void averageAnalysisNeedsTwoCategories() {
        assertTrue(new AverageSpendingAnalysis()
                .detectAnomalies(summary("2500", "300", totals(dining, "300"))).isEmpty());
    }

    @Test
    void expensesAboveIncomeRaiseHighAlert() {
        List<Alert> alerts = new AverageSpendingAnalysis()
                .detectAnomalies(summary("1000", "1200", totals(dining, "600", groceries, "600")));
        assertEquals(1, alerts.size());
        assertEquals(AlertSeverity.HIGH, alerts.get(0).getSeverity());
    }

    @Test
    void multiplierIsConfigurable() {
        SpendingSummary s = summary("2500", "300", totals(dining, "200", groceries, "100"));
        assertTrue(new AverageSpendingAnalysis(new BigDecimal("1.5")).detectAnomalies(s).isEmpty());
        assertEquals(1, new AverageSpendingAnalysis(new BigDecimal("1.2")).detectAnomalies(s).size());
    }

    // ---------- SavingsAdvisor ----------
    @Test
    void advisorSaysOnTrackWhenBalanceCoversTheGoal() {
        FinancialGoal goal = new FinancialGoal(1, "Laptop", new BigDecimal("1200"), new BigDecimal("0"), LocalDate.now().plusMonths(6));
        List<SavingSuggestion> out = new SavingsAdvisor(new FallbackAIService())
                .generateAdvice(goal, summary("2500", "1000", totals(dining, "1000")));
        assertTrue(out.get(0).getDescription().contains("aim for"));
    }

    @Test
    void advisorCutsLargestCategoriesToCloseTheGap() {
        FinancialGoal goal = new FinancialGoal(1, "Laptop", new BigDecimal("3600"), new BigDecimal("600"), LocalDate.now().plusMonths(6));
        SpendingSummary s = summary("2400", "2100",
                totals(groceries, "700", dining, "650", entertainment, "450", transport, "300"));
        List<SavingSuggestion> out = new SavingsAdvisor(new FallbackAIService()).generateAdvice(goal, s);
        // needed 500/month, available 300 -> gap 200 = 140 (Groceries) + 60 (Dining)
        assertEquals(0, new BigDecimal("140.00").compareTo(out.get(2).getSuggestedAmount()));
        assertTrue(out.get(2).getDescription().contains("Groceries"));
        assertEquals(0, new BigDecimal("60.00").compareTo(out.get(3).getSuggestedAmount()));
        assertTrue(out.get(3).getDescription().contains("Dining"));
    }

    @Test
    void advisorLinksSuggestionsToMatchingAlerts() {
        FinancialGoal goal = new FinancialGoal(1, "Laptop", new BigDecimal("3600"), new BigDecimal("600"), LocalDate.now().plusMonths(6));
        SpendingSummary s = summary("2400", "2100", totals(groceries, "700", dining, "650"));
        SavingsAdvisor advisor = new SavingsAdvisor(new FallbackAIService());
        advisor.receiveAlerts(List.of(new Alert("Dining budget exceeded", AlertSeverity.HIGH)));
        List<SavingSuggestion> out = advisor.generateAdvice(goal, s);
        assertEquals(0, out.get(2).getAddressedAlerts().size());   // Groceries
        assertEquals(1, out.get(3).getAddressedAlerts().size());   // Dining
    }

    @Test
    void advisorReportsReachedGoal() {
        FinancialGoal goal = new FinancialGoal(1, "Trip", new BigDecimal("500"), new BigDecimal("500"));
        List<SavingSuggestion> out = new SavingsAdvisor(new FallbackAIService())
                .generateAdvice(goal, summary("1000", "500", totals(dining, "500")));
        assertTrue(out.get(0).getDescription().contains("already reached"));
    }

    // ---------- categorization strategies ----------
    private KeywordCategorization keyword() {
        Map<String, Category> k = new LinkedHashMap<>();
        k.put("pizza", dining);
        return new KeywordCategorization(k, other);
    }

    @Test
    void aiCategorizationFallsBackToKeywordWhenAiHasNoAnswer() {
        AICategorization s = new AICategorization(new FallbackAIService(), List.of(dining, other), keyword());
        assertEquals(dining, s.categorize(expense("Pizza Hut", "30")));
        assertEquals(other, s.categorize(expense("Gym membership", "40")));
    }

    @Test
    void aiCategorizationUsesTheAiAnswerWhenItIsAKnownCategory() {
        AIService fixed = new AIService() {
            public String analyzeSpending(SpendingSummary s) { return ""; }
            public String generateAdvice(SpendingSummary s, FinancialGoal g) { return ""; }
            public String suggestCategory(String d) { return "groceries"; }
        };
        AICategorization s = new AICategorization(fixed, List.of(groceries, other), keyword());
        assertEquals(groceries, s.categorize(expense("Pizza Hut", "30")));
    }

    // ---------- FinanceManager + SpendingAnalyzer ----------
    @Test
    void managerCategorizesStoresAndSummarisesOnlyTheChosenMonth() {
        User user = new User(1, "Test", "t@example.com");
        Account account = new Account(1, "Main", new BigDecimal("0.00"));
        user.addAccount(account);
        FallbackAIService ai = new FallbackAIService();
        SpendingAnalyzer analyzer = new SpendingAnalyzer(user, NOV, new AverageSpendingAnalysis(), ai);
        FinanceManager fm = new FinanceManager(user, account, analyzer, new SavingsAdvisor(ai), keyword());

        Transaction pizza = expense("Pizza Hut", "30");
        fm.recordTransaction(pizza);
        fm.recordTransaction(new Transaction(ids++, new BigDecimal("999"), LocalDate.of(2026, 10, 5),
                "Pizza (October)", TransactionType.EXPENSE));
        fm.recordTransaction(new Transaction(ids++, new BigDecimal("1000"), LocalDate.of(2026, 11, 1),
                "Salary", TransactionType.INCOME));

        assertSame(dining, pizza.getCategory());
        SpendingSummary s = fm.getSummary();
        assertEquals(0, new BigDecimal("30.00").compareTo(s.getTotalExpenses()));
        assertEquals(0, new BigDecimal("970.00").compareTo(s.getAvailableBalance()));
        assertFalse(s.getCategoryTotals().isEmpty());
    }
}
