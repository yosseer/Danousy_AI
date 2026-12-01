import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SavingSuggestion {
    private final String description;
    private final BigDecimal suggestedAmount;
    private final List<Alert> addressedAlerts;   // "addresses" relation (0..*)

    public SavingSuggestion(String description, BigDecimal suggestedAmount, List<Alert> addressedAlerts) {
        this.description = description;
        this.suggestedAmount = suggestedAmount;
        this.addressedAlerts = new ArrayList<>(addressedAlerts);
    }

    public String getDescription() { return description; }
    public BigDecimal getSuggestedAmount() { return suggestedAmount; }
    public List<Alert> getAddressedAlerts() { return Collections.unmodifiableList(addressedAlerts); }

    @Override
    public String toString() {
        String amount = suggestedAmount.signum() > 0 ? ": about " + suggestedAmount + " TND/month" : "";
        return description + amount;
    }
}
