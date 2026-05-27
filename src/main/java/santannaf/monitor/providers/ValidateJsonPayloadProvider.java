package santannaf.monitor.providers;

import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationPlan;

import java.util.Map;

public interface ValidateJsonPayloadProvider {

    ValidationOutcome validate(Map<String, String> bodiesById, ValidationPlan plan, String defaultSourceId);
}
