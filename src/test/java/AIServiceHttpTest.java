import org.junit.jupiter.api.Test;

/** Runs the local mock-HTTP integration checks as part of `mvn test`. */
class AIServiceHttpTest {
    @Test
    void realAiHttpContractAndOfflineFallback() throws Exception {
        AIIntegrationCheck.main(new String[0]);
    }
}
