/** Selects Gemini, OpenAI or offline via environment variables (no API keys in source control). */
public final class AIServiceFactory {
    private AIServiceFactory() { }

    public static AIService create() {
        String geminiKey = System.getenv("GEMINI_API_KEY");
        String openaiKey = System.getenv("OPENAI_API_KEY");
        String requested = System.getenv("AI_PROVIDER");
        String provider = requested == null ? "auto" : requested.trim().toLowerCase(java.util.Locale.ROOT);
        if ("offline".equals(provider)) return new FallbackAIService();
        if ("gemini".equals(provider) || ("auto".equals(provider) && isSet(geminiKey))) {
            if (!isSet(geminiKey)) return new FallbackAIService();
            String model = System.getenv("GEMINI_MODEL");
            if (!isSet(model)) model = "gemini-3.5-flash-lite";
            return new GeminiService(geminiKey, model);
        }
        if ("openai".equals(provider) || ("auto".equals(provider) && isSet(openaiKey))) {
            if (!isSet(openaiKey)) return new FallbackAIService();
            String model = System.getenv("OPENAI_MODEL");
            if (!isSet(model)) model = "gpt-4o-mini";
            return new OpenAIService(openaiKey, model);
        }
        return new FallbackAIService();
    }

    public static boolean isConfigured() { return !(create() instanceof FallbackAIService); }

    public static String providerName() {
        AIService service = create();
        if (service instanceof GeminiService) return "Gemini";
        if (service instanceof OpenAIService) return "OpenAI";
        return "Offline";
    }

    private static boolean isSet(String value) { return value != null && !value.isBlank(); }
}
