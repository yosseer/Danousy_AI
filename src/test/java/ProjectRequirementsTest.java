import org.junit.jupiter.api.Test;

/** Maven/JUnit entry point for the dependency-free regression checks. */
class ProjectRequirementsTest {
    @Test
    void allProjectRequirements() throws Exception {
        ProjectRequirementsCheck.main(new String[0]);
    }
}
