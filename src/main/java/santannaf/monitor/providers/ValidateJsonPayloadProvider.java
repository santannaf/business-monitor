package santannaf.monitor.providers;

import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationRule;

public interface ValidateJsonPayloadProvider {

    ValidationOutcome validate(String payload, ValidationRule rule);
}
