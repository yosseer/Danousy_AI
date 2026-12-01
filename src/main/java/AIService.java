import java.util.List;

/** Contract used by the analyzer, categorizer and savings advisor. */
public interface AIService {
    String analyzeSpending(SpendingSummary summary);

    String generateAdvice(SpendingSummary summary, FinancialGoal goal);

    /** Backwards-compatible extension: include detected alerts in the AI's advice. */
    default String generateAdvice(SpendingSummary summary, FinancialGoal goal, List<Alert> alerts) {
        return generateAdvice(summary, goal);
    }

    /** Optional richer context: available only when a goal has a dated, deterministic plan. */
    default String generateAdvice(SpendingSummary summary, FinancialGoal goal,
                                  List<Alert> alerts, SavingsPlan plan) {
        return generateAdvice(summary, goal, alerts);
    }

    String suggestCategory(String description);

    /** Restrict suggestions to categories that the application's UI actually supports. */
    default String suggestCategory(String description, List<Category> availableCategories) {
        return suggestCategory(description);
    }
}
