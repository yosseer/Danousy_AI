import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** Standalone, dependency-free executable checks: works with just JDK 17+, no external keys. */
public final class ProjectRequirementsCheck {
    private static int passed;
    private static final YearMonth NOV = YearMonth.of(2026, 11);
    private static final Category DINING = new Category(1, "Dining");
    private static final Category GROCERIES = new Category(2, "Groceries");

    public static void main(String[] args) throws Exception {
        User u = new User(1, "Tester", "tester@example.com");
        Account a = new Account(1, "Main", BigDecimal.ZERO);
        u.addAccount(a);
        check(u.getBudgets().isEmpty(), "budgets start empty, not fixed by programmer");

        Budget food = new Budget(1, DINING, money("500"), NOV);
        u.saveBudget(food);
        check(u.getBudgetsForPeriod(NOV).size() == 1, "user can set budget");
        check(food.getRemaining(money("350")).compareTo(money("150")) == 0, "remaining budget");
        check(food.getUsagePercentage(money("550")).compareTo(money("110")) == 0, "usage above 100%");
        u.saveBudget(new Budget(2, DINING, money("400"), NOV));
        check(u.getBudgets().size() == 1 && u.getBudget(DINING, NOV).getLimit().compareTo(money("400")) == 0,
                "editing replaces budget for same category and month");
        u.saveBudget(new Budget(3, DINING, money("100"), NOV.plusMonths(1)));
        check(u.getBudgets().size() == 2, "budgets are separated by month");
        check(u.removeBudget(DINING, NOV.plusMonths(1)), "deleting a budget");
        check(u.getBudgets().size() == 1, "deletion preserves other months");
        u.saveBudget(new Budget(2, DINING, money("400"), NOV.plusMonths(1)));
        check(u.getBudget(DINING, NOV) == null && u.getBudgets().size() == 1,
                "editing a budget's month moves it instead of duplicating the old entry");
        u.saveBudget(new Budget(2, DINING, money("400"), NOV));
        fails(() -> new Budget(4, DINING, money("0"), NOV), "zero budget rejected");

        KeywordCategorization keyword = new KeywordCategorization(Map.of("pizza", DINING), GROCERIES);
        AIService offline = new FallbackAIService();
        SpendingAnalyzer analyzer = new SpendingAnalyzer(u, NOV,
                new ThresholdAnalysis(u::getBudgets, money("80")), offline);
        FinanceManager finance = new FinanceManager(u, a, analyzer, new SavingsAdvisor(offline), keyword);
        finance.recordTransaction(new Transaction(1, money("1500"), LocalDate.of(2026, 11, 1),
                "Salary", TransactionType.INCOME));
        finance.recordTransaction(new Transaction(2, money("300"), LocalDate.of(2026, 11, 6),
                "Pizza", TransactionType.EXPENSE));
        finance.recordTransaction(new Transaction(3, money("150"), LocalDate.of(2026, 11, 10),
                "Pizza", TransactionType.EXPENSE));
        finance.recordTransaction(new Transaction(4, money("200"), LocalDate.of(2026, 10, 2),
                "Pizza October", TransactionType.EXPENSE));
        Account savings = new Account(2, "Secondary", money("100"));
        u.addAccount(savings);
        finance.recordTransaction(savings, new Transaction(5, money("10"), LocalDate.of(2026, 11, 20),
                "Extra income", TransactionType.INCOME));
        check(savings.getBalance().compareTo(money("110")) == 0, "records money on selected account");
        SpendingSummary s = finance.getSummary();
        check(s.getTotalIncome().compareTo(money("1510")) == 0,
                "income across multiple accounts is exact");
        check(s.getTotalExpenses().compareTo(money("450")) == 0, "monthly expenses exclude other months");
        check(s.getSpent(DINING).compareTo(money("450")) == 0, "category totals exact");
        check(s.getAvailableBalance().compareTo(money("1060")) == 0, "income minus expenses");
        check(analyzer.detectAnomalies().stream().anyMatch(x -> x.getSeverity() == AlertSeverity.HIGH),
                "overspending creates high-severity alert");
        u.saveBudget(new Budget(5, DINING, money("600"), NOV));
        check(analyzer.detectAnomalies().isEmpty(), "changing budget immediately changes alert rule");
        u.saveBudget(new Budget(6, DINING, money("500"), NOV));
        check(analyzer.detectAnomalies().size() == 1, "warning at configured 80 percent");
        analyzer.setPeriod(YearMonth.of(2026, 10));
        check(analyzer.calculateSpending().getTotalExpenses().compareTo(money("200")) == 0,
                "analyzer switches month");
        check(analyzer.detectAnomalies().isEmpty(), "only matching month's budgets count");
        analyzer.setPeriod(NOV);
        analyzer.setAnalysisStrategy(new AverageSpendingAnalysis(money("1.5")));
        check(analyzer.detectAnomalies().isEmpty(), "alternate strategy is interchangeable");
        analyzer.setAnalysisStrategy(new ThresholdAnalysis(u::getBudgets, money("80")));
        fails(() -> new ThresholdAnalysis(u::getBudgets, money("105")), "invalid percent rejected");

        FinancialGoal goal = new FinancialGoal(1, "Laptop", money("3000"), money("1200"));
        check(goal.getProgress().compareTo(money("40")) == 0, "goal progress = 40 percent");
        goal.addSavings(money("300"));
        check(goal.getProgress().compareTo(money("50")) == 0, "contribution increases goal progress");
        fails(() -> goal.addSavings(money("-1")), "negative savings rejected");
        SavingsAdvisor advisor = finance.getAdvisor();
        advisor.receiveAlerts(analyzer.detectAnomalies());
        check(!advisor.generateAdvice(goal, finance.getSummary()).isEmpty(), "advisor suggests savings");
        check(new ManualCategorization().categorize(new Transaction(5, money("1"),
                LocalDate.now(), "unknown", TransactionType.EXPENSE)) == null, "manual categorization can be empty");

        testGeminiHttp();
        System.out.println("PASS: " + passed + " standalone project requirement checks");
    }

    private static void testGeminiHttp() throws Exception {
        AtomicReference<String> seenRequest = new AtomicReference<>();
        AtomicReference<String> seenKey = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> {
            seenKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            seenRequest.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Dining\"}]}}]}";
            send(exchange, 200, body);
        });
        server.createContext("/quota", exchange -> send(exchange, 429, "{\"error\":{\"message\":\"quota\"}}"));
        server.start();
        try {
            String root = "http://127.0.0.1:" + server.getAddress().getPort();
            GeminiService live = new GeminiService("test-secret", "test-model", URI.create(root + "/ok"),
                    HttpClient.newHttpClient(), new FallbackAIService());
            String category = live.suggestCategory("Pizza place", List.of(DINING, GROCERIES));
            check("Dining".equals(category), "Gemini JSON response parsed");
            check("test-secret".equals(seenKey.get()), "Gemini API key sent as header");
            check(!seenRequest.get().contains("test-secret"), "API key never in body");
            check(seenRequest.get().contains("Pizza place") && seenRequest.get().contains("Dining"),
                    "Gemini prompt contains transaction and allowed categories");
            SpendingSummary summary = new SpendingSummary(NOV, money("1000"), money("400"),
                    money("600"), Map.of(DINING, money("400")));
            FinancialGoal goal = new FinancialGoal(1, "Laptop", money("3000"), money("500"));
            Alert alert = new Alert("Dining budget exceeded", AlertSeverity.HIGH);
            live.generateAdvice(summary, goal, List.of(alert));
            check(seenRequest.get().contains("Dining budget exceeded"), "Gemini receives anomalies");
            check(seenRequest.get().contains("Laptop"), "Gemini receives goal");
            GeminiService quota = new GeminiService("test-secret", "test-model", URI.create(root + "/quota"),
                    HttpClient.newHttpClient(), new FallbackAIService());
            check(quota.generateAdvice(summary, goal).contains("[Offline fallback]"), "HTTP 429 triggers offline advice");
            check(new GeminiService("", "test-model", URI.create(root + "/ok"),
                    HttpClient.newHttpClient(), new FallbackAIService())
                    .analyzeSpending(summary).contains("[Offline fallback]"), "no key triggers offline");
        } finally { server.stop(0); }
    }

    private static BigDecimal money(String s) { return new BigDecimal(s); }
    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("FAILED: " + description);
        passed++;
    }
    private static void fails(Runnable action, String description) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { passed++; return; }
        throw new AssertionError("FAILED (no rejection): " + description);
    }
    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String text)
            throws java.io.IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }
}
