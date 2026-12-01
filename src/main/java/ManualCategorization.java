public class ManualCategorization implements CategorizationStrategy {
    @Override
    public Category categorize(Transaction t) {
        return t.getCategory();
    }
}
