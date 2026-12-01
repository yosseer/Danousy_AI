import java.util.List;

/**
 * Third categorization strategy: asks the AIService for a category name and maps it to one of the
 * known categories. If the AI has no answer (or an unknown one), the fallback strategy decides.
 */
public class AICategorization implements CategorizationStrategy {
    private final AIService aiService;
    private final List<Category> knownCategories;
    private final CategorizationStrategy fallback;

    public AICategorization(AIService aiService, List<Category> knownCategories,
                            CategorizationStrategy fallback) {
        this.aiService = aiService;
        this.knownCategories = List.copyOf(knownCategories);
        this.fallback = fallback;
    }

    @Override
    public Category categorize(Transaction t) {
        try {
            String answer = aiService.suggestCategory(t.getDescription(), knownCategories);
            if (answer != null) {
                for (Category c : knownCategories) {
                    if (c.getName().equalsIgnoreCase(answer.trim())) return c;
                }
            }
        } catch (RuntimeException e) {
            // AI failed: use the fallback below
        }
        return fallback.categorize(t);
    }
}
