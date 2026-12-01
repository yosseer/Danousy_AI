import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Run with java -ea GoalDeadlineAndThemeCheck; does not need a real API or JavaFX. */
public class GoalDeadlineAndThemeCheck {
    private static void check(boolean valid, String note) {
        if (!valid) throw new AssertionError(note);
    }
    private static void fails(Runnable action, String note) {
        try { action.run(); throw new AssertionError("Expected rejection: " + note); }
        catch (IllegalArgumentException expected) { }
    }
    public static void main(String[] ignored) {
        LocalDate today = LocalDate.now();
        Category dining = new Category(1, "Dining");
        FinancialGoal laptop = new FinancialGoal(1, "Laptop", new BigDecimal("2900"),
                new BigDecimal("200"), today.plusMonths(6));
        SpendingSummary summary = new SpendingSummary(YearMonth.from(today),
                new BigDecimal("3000"), new BigDecimal("300"), new BigDecimal("2700"),
                Map.of(dining, new BigDecimal("300")));
        SavingsAdvisor advisor = new SavingsAdvisor(new FallbackAIService());
        SavingsPlan original = advisor.calculatePlan(laptop, summary, today);
        check(original.getMonthsRemaining() == 6, "explicit six-month deadline");
        check(original.getMonthlyNeeded().compareTo(new BigDecimal("450.00")) == 0,
                "2700/6 equals 450/month only when the user sets six-month deadline");
        laptop.extendDeadline(today.plusMonths(9));
        SavingsPlan extended = advisor.calculatePlan(laptop, summary, today);
        check(extended.getMonthsRemaining() == 9, "extended deadline yields 9 months");
        check(extended.getMonthlyNeeded().compareTo(new BigDecimal("300.00")) == 0,
                "extended deadline lowers payment to 300/month");
        fails(() -> laptop.extendDeadline(today.plusMonths(8)), "deadline cannot be shortened via extension");
        fails(() -> laptop.extendDeadline(today.minusDays(1)), "past deadline not allowed");

        advisor.setMonthlySafetyReserve(new BigDecimal("2500"));
        SavingsPlan reserved = advisor.calculatePlan(laptop, summary, today);
        check(reserved.getEstimatedMonthlySurplus().compareTo(new BigDecimal("200.00")) == 0,
                "reserved bills reduce estimated monthly surplus");
        check(reserved.getShortfall().compareTo(new BigDecimal("100.00")) == 0,
                "correct shortfall when reserve is included");
        List<SavingSuggestion> suggestions = advisor.generateAdvice(laptop, summary, today);
        check(suggestions.get(0).getDescription().contains("NOT guaranteed"),
                "display must not mistake income minus spending for cash safe to transfer");
        check(suggestions.stream().anyMatch(x -> x.getDescription().contains("Extend")),
                "shortfall can be solved by extending deadline");
        fails(() -> advisor.setMonthlySafetyReserve(new BigDecimal("-1")), "negative reserve");

        FinancialGoal legacy = new FinancialGoal(2, "Old", new BigDecimal("1000"), BigDecimal.ZERO);
        check(legacy.getDeadline() == null, "legacy goals have no secret six-month deadline");
        check(advisor.generateAdvice(legacy, summary, today).get(0).getDescription()
                .contains("Set a deadline"), "missing deadline must be explained");
        legacy.extendDeadline(today.plusMonths(2));
        check(legacy.getDeadline().equals(today.plusMonths(2)), "older goals can add deadline");

        FinancialGoal completed = new FinancialGoal(3, "Done", new BigDecimal("1000"),
                new BigDecimal("1000"), today.plusMonths(1));
        check(advisor.generateAdvice(completed, summary, today).get(0).getDescription()
                .contains("already reached"), "completed goal" );

        FinancialGoal dueSoon = new FinancialGoal(4,"Ticket",new BigDecimal("90"),
                BigDecimal.ZERO,today.plusDays(1));
        check(advisor.calculatePlan(dueSoon,summary,today).getMonthlyNeeded()
                .compareTo(new BigDecimal("90.00"))==0,"one-day deadline needs entire amount");

        Budget budget = new Budget(1,dining,new BigDecimal("250"),YearMonth.from(today));
        check(budget.getRemaining(new BigDecimal("400")).compareTo(new BigDecimal("-150"))==0,
                "user-defined budget still detects overage");
        List<Alert> alerts = new ThresholdAnalysis(List.of(budget), new BigDecimal("80"))
                .detectAnomalies(summary);
        check(alerts.size()==1 && alerts.get(0).getSeverity()==AlertSeverity.HIGH,
                "threshold strategy still detects overspending");
        System.out.println("PASS: 14 savings-deadline, reserve, and budget/strategy checks");
    }
}
