import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Run without Maven or a real API key:
 *   javac -d build 3_reference_existing_classes_only_if_needed/*.java 1_new_classes/{...}.java 2_tests/AIIntegrationCheck.java
 *   java -cp build AIIntegrationCheck
 * Uses a local fake HTTP server to verify the real HTTP integration.
 */
public final class AIIntegrationCheck {
    private AIIntegrationCheck() { }

    public static void main(String[] args) throws Exception {
        AtomicReference<String> lastRequest = new AtomicReference<>("");
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastRequest.set(request);
            calls.incrementAndGet();
            String text = request.contains("Choose exactly ONE category")
                    ? "Dining" : "Review Dining spending\\nSave 80 TND next month.";
            String body = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + text + "\"}}]}";
            send(exchange, 200, body);
        });
        server.createContext("/unauthorized", exchange -> send(exchange, 401,
                "{\"error\":{\"message\":\"invalid key\"}}"));
        server.createContext("/bad-response", exchange -> send(exchange, 200, "{\"choices\":[]}"));
        server.start();
        try {
            String root = "http://127.0.0.1:" + server.getAddress().getPort();
            AIService fallback = new FallbackAIService();
            OpenAIService ai = service("local-test-key", root + "/ok", fallback);
            Category dining = new Category(1, "Dining");
            Category other = new Category(2, "Other");
            SpendingSummary summary = new SpendingSummary(
                    new BigDecimal("2000"), new BigDecimal("600"),
                    new BigDecimal("1400"), Map.of(dining, new BigDecimal("600")));
            FinancialGoal goal = new FinancialGoal(1, "Laptop", new BigDecimal("3000"),
                    new BigDecimal("1200"));
            Alert alert = new Alert("Dining budget exceeded by 100 TND", AlertSeverity.HIGH);

            String advice = ai.generateAdvice(summary, goal, List.of(alert));
            check(advice.contains("Review Dining spending\nSave 80 TND"),
                    "response text should be decoded and returned");
            check(lastRequest.get().contains("Dining budget exceeded by 100 TND"),
                    "prompt must contain detected anomalies");
            check(lastRequest.get().contains("Laptop"), "prompt must contain the savings goal");
            check(lastRequest.get().contains("2000"), "prompt must contain spending summary");
            check(!lastRequest.get().contains("local-test-key"), "key must not be in JSON body");

            String category = ai.suggestCategory("Pizza restaurant", List.of(dining, other));
            check(category.equals("Dining"), "AI category must be parsed");
            check(lastRequest.get().contains("Dining, Other"), "category list must be included");
            AICategorization categorizer = new AICategorization(ai, List.of(dining, other),
                    new KeywordCategorization(Map.of("pizza", dining), other));
            Transaction pizza = new Transaction(1, BigDecimal.TEN,
                    java.time.LocalDate.now(), "Pizza restaurant", TransactionType.EXPENSE);
            check(categorizer.categorize(pizza).equals(dining), "categorizer should return matching category");

            int before = calls.get();
            String offline = service("", root + "/ok", fallback).generateAdvice(summary, goal);
            check(offline.contains("[Offline fallback]"), "missing key must use offline advice");
            check(calls.get() == before, "missing key must not make HTTP requests");
            check(service("wrong-key", root + "/unauthorized", fallback)
                    .generateAdvice(summary, goal).contains("[Offline fallback]"),
                    "401 should trigger fallback without throwing");
            check(service("some-key", root + "/bad-response", fallback)
                    .analyzeSpending(summary).contains("[Offline fallback]"),
                    "malformed API response should trigger fallback");
            System.out.println("PASS: real HTTP request shape, response decoding, alerts in advice, "
                    + "category mapping, missing key, HTTP 401 and invalid responses.");
        } finally {
            server.stop(0);
        }
    }

    private static OpenAIService service(String key, String url, AIService fallback) {
        return new OpenAIService(key, "test-model", URI.create(url),
                HttpClient.newHttpClient(), fallback);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange,
                             int status, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var stream = exchange.getResponseBody()) { stream.write(bytes); }
    }
}
