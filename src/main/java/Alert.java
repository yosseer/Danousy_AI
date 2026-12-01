import java.time.LocalDate;

public class Alert {
    private final String message;
    private final AlertSeverity severity;
    private final LocalDate date;

    public Alert(String message, AlertSeverity severity, LocalDate date) {
        this.message = message;
        this.severity = severity;
        this.date = date;
    }

    public Alert(String message, AlertSeverity severity) {
        this(message, severity, LocalDate.now());
    }

    public String getMessage() { return message; }
    public AlertSeverity getSeverity() { return severity; }
    public LocalDate getDate() { return date; }

    @Override
    public String toString() {
        return "[" + severity + "] " + message;
    }
}
