import java.util.Map;

public class KeywordCategorization implements CategorizationStrategy {
    private final Map<String, Category> keywords;
    private final Category defaultCategory;

    public KeywordCategorization(Map<String, Category> keywords, Category defaultCategory) {
        this.keywords = keywords;
        this.defaultCategory = defaultCategory;
    }

    @Override
    public Category categorize(Transaction t) {
        String d = t.getDescription().toLowerCase();
        for (Map.Entry<String, Category> e : keywords.entrySet()) {
            if (d.contains(e.getKey())) return e.getValue();
        }
        return defaultCategory;
    }
}
