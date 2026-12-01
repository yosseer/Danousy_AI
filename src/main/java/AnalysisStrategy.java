import java.util.List;

public interface AnalysisStrategy {
    List<Alert> detectAnomalies(SpendingSummary summary);
}
