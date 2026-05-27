package santannaf.monitor.dataproviders.catalog;

import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import santannaf.monitor.config.BusinessMonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.CompareProperties;
import santannaf.monitor.config.BusinessMonitorProperties.MonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.RequestProperties;
import santannaf.monitor.config.BusinessMonitorProperties.RuleProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ScheduleProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ValidationPlanProperties;
import santannaf.monitor.entities.CompareReference;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSchedule;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.exceptions.InvalidMonitorConfigurationException;
import santannaf.monitor.providers.FindMonitorDefinitionProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class PropertiesMonitorDefinitionsDataProvider implements ListMonitorDefinitionsProvider, FindMonitorDefinitionProvider {

    private final List<MonitorDefinition> definitions;
    private final Map<String, MonitorDefinition> byId;

    public PropertiesMonitorDefinitionsDataProvider(BusinessMonitorProperties properties) {
        validate(properties);
        ZoneId timeZone = resolveTimeZone(properties);
        List<MonitorDefinition> built = properties.monitors().stream()
                .map(monitor -> toDefinition(monitor, timeZone))
                .toList();
        this.definitions = List.copyOf(built);
        LinkedHashMap<String, MonitorDefinition> index = new LinkedHashMap<>();
        for (MonitorDefinition definition : this.definitions) {
            index.put(definition.id(), definition);
        }
        this.byId = Collections.unmodifiableMap(index);
    }

    @Override
    public List<MonitorDefinition> findAll() {
        return definitions;
    }

    @Override
    public List<MonitorDefinition> findEnabled() {
        return definitions.stream().filter(MonitorDefinition::enabled).toList();
    }

    @Override
    public Optional<MonitorDefinition> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    private static ZoneId resolveTimeZone(BusinessMonitorProperties properties) {
        if (properties.scheduler() != null && properties.scheduler().timeZone() != null) {
            return properties.scheduler().timeZone();
        }
        return ZoneId.systemDefault();
    }

    private static MonitorDefinition toDefinition(MonitorProperties monitor, ZoneId timeZone) {
        ScheduleProperties schedule = monitor.schedule();
        MonitorSchedule monitorSchedule = new MonitorSchedule(schedule != null ? schedule.cron() : null, timeZone);
        List<HttpRequestDefinition> requests = toRequests(monitor.requests());
        String defaultSourceId = requests.isEmpty() ? null : requests.getFirst().id();
        ValidationPlan plan = toValidationPlan(monitor.validation(), defaultSourceId);
        return new MonitorDefinition(
                monitor.id(),
                monitor.team(),
                monitor.name(),
                monitor.description(),
                monitor.enabled(),
                monitor.severity(),
                monitorSchedule,
                requests,
                plan);
    }

    private static List<HttpRequestDefinition> toRequests(List<RequestProperties> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        List<HttpRequestDefinition> result = new ArrayList<>(source.size());
        for (RequestProperties request : source) {
            result.add(new HttpRequestDefinition(
                    request.id(),
                    request.method(),
                    request.url(),
                    request.connectTimeoutMillis(),
                    request.readTimeoutMillis()));
        }
        return List.copyOf(result);
    }

    private static ValidationPlan toValidationPlan(ValidationPlanProperties validation, String defaultSourceId) {
        if (validation == null) {
            return new ValidationPlan(0, List.of());
        }
        List<RuleProperties> rules = validation.rules() == null ? List.of() : validation.rules();
        List<ValidationRule> mapped = new ArrayList<>(rules.size());
        for (RuleProperties rule : rules) {
            String source = isBlank(rule.source()) ? defaultSourceId : rule.source();
            CompareReference compare = toCompareReference(rule.compare());
            mapped.add(new ValidationRule(
                    source,
                    rule.jsonPath(),
                    rule.operator(),
                    rule.expectedValue(),
                    rule.arrayMode(),
                    compare));
        }
        return new ValidationPlan(validation.expectedHttpStatus(), mapped);
    }

    private static CompareReference toCompareReference(CompareProperties compare) {
        if (compare == null) {
            return null;
        }
        return new CompareReference(compare.source(), compare.jsonPath());
    }

    private static void validate(BusinessMonitorProperties properties) {
        if (properties == null) {
            return;
        }
        List<MonitorProperties> monitors = properties.monitors();
        Set<String> seenIds = new HashSet<>();
        for (int index = 0; index < monitors.size(); index++) {
            MonitorProperties monitor = monitors.get(index);
            String identifier = identifierFor(monitor, index);
            validateIdentity(monitor, identifier, seenIds);
            validateBasics(monitor, identifier);
            Set<String> requestIds = validateRequests(monitor, identifier);
            validateValidation(monitor, identifier, requestIds);
            if (monitor.enabled()) {
                validateEnabled(monitor, identifier, requestIds);
            }
        }
    }

    private static void validateIdentity(MonitorProperties monitor, String identifier, Set<String> seenIds) {
        String id = monitor.id();
        if (id == null || id.isBlank()) {
            throw new InvalidMonitorConfigurationException(identifier, "id", "must not be blank");
        }
        if (!seenIds.add(id)) {
            throw new InvalidMonitorConfigurationException(identifier, "id", "duplicate id '" + id + "'");
        }
    }

    private static void validateBasics(MonitorProperties monitor, String identifier) {
        if (isBlank(monitor.team())) {
            throw new InvalidMonitorConfigurationException(identifier, "team", "must not be blank");
        }
        if (isBlank(monitor.name())) {
            throw new InvalidMonitorConfigurationException(identifier, "name", "must not be blank");
        }
    }

    private static Set<String> validateRequests(MonitorProperties monitor, String identifier) {
        List<RequestProperties> requests = monitor.requests();
        if (requests == null || requests.isEmpty()) {
            if (monitor.enabled()) {
                throw new InvalidMonitorConfigurationException(identifier, "requests",
                        "must contain at least one request when enabled=true");
            }
            return Set.of();
        }
        Set<String> ids = new LinkedHashSet<>();
        for (int i = 0; i < requests.size(); i++) {
            RequestProperties request = requests.get(i);
            String requestPath = "requests[" + i + "]";
            if (isBlank(request.id())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".id", "must not be blank");
            }
            if (!ids.add(request.id())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".id",
                        "duplicate request id '" + request.id() + "'");
            }
            if (request.method() != null && !request.method().isBlank() && !"GET".equalsIgnoreCase(request.method())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".method",
                        "only GET is supported in the MVP");
            }
        }
        return ids;
    }

    private static void validateValidation(MonitorProperties monitor, String identifier, Set<String> requestIds) {
        ValidationPlanProperties validation = monitor.validation();
        if (validation == null) {
            if (monitor.enabled()) {
                throw new InvalidMonitorConfigurationException(identifier, "validation",
                        "must be provided when enabled=true");
            }
            return;
        }
        if (monitor.enabled() && (validation.expectedHttpStatus() < 100 || validation.expectedHttpStatus() > 599)) {
            throw new InvalidMonitorConfigurationException(identifier, "validation.expected-http-status",
                    "must be in [100, 599] range");
        }
        List<RuleProperties> rules = validation.rules();
        if (rules == null || rules.isEmpty()) {
            if (monitor.enabled()) {
                throw new InvalidMonitorConfigurationException(identifier, "validation.rules",
                        "must contain at least one rule when enabled=true");
            }
            return;
        }
        for (int i = 0; i < rules.size(); i++) {
            RuleProperties rule = rules.get(i);
            String rulePath = "validation.rules[" + i + "]";
            if (!isBlank(rule.source()) && !requestIds.contains(rule.source())) {
                throw new InvalidMonitorConfigurationException(identifier, rulePath + ".source",
                        "references unknown request id '" + rule.source() + "'");
            }
            CompareProperties compare = rule.compare();
            if (compare != null) {
                if (!isBlank(rule.expectedValue())) {
                    throw new InvalidMonitorConfigurationException(identifier, rulePath,
                            "must not declare both expected-value and compare");
                }
                if (isBlank(compare.source())) {
                    throw new InvalidMonitorConfigurationException(identifier, rulePath + ".compare.source",
                            "must not be blank");
                }
                if (!requestIds.contains(compare.source())) {
                    throw new InvalidMonitorConfigurationException(identifier, rulePath + ".compare.source",
                            "references unknown request id '" + compare.source() + "'");
                }
                if (isBlank(compare.jsonPath())) {
                    throw new InvalidMonitorConfigurationException(identifier, rulePath + ".compare.json-path",
                            "must not be blank");
                }
            }
        }
    }

    private static void validateEnabled(MonitorProperties monitor, String identifier, Set<String> requestIds) {
        if (monitor.schedule() == null || isBlank(monitor.schedule().cron())) {
            throw new InvalidMonitorConfigurationException(identifier, "schedule.cron",
                    "must not be blank when enabled=true");
        }
        if (!CronExpression.isValidExpression(monitor.schedule().cron())) {
            throw new InvalidMonitorConfigurationException(identifier, "schedule.cron",
                    "invalid Spring cron expression: '" + monitor.schedule().cron() + "'");
        }
        List<RequestProperties> requests = monitor.requests();
        for (int i = 0; i < requests.size(); i++) {
            RequestProperties request = requests.get(i);
            String requestPath = "requests[" + i + "]";
            if (isBlank(request.url())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".url",
                        "must not be blank when enabled=true");
            }
            if (!isAbsoluteHttpUrl(request.url())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".url",
                        "must be an absolute http or https URL");
            }
            if (request.method() == null || !"GET".equalsIgnoreCase(request.method())) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".method", "must be GET");
            }
            if (request.connectTimeoutMillis() <= 0) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".connect-timeout-millis",
                        "must be greater than zero");
            }
            if (request.readTimeoutMillis() <= 0) {
                throw new InvalidMonitorConfigurationException(identifier, requestPath + ".read-timeout-millis",
                        "must be greater than zero");
            }
        }
        ValidationPlanProperties validation = monitor.validation();
        if (validation == null) {
            throw new InvalidMonitorConfigurationException(identifier, "validation",
                    "must be provided when enabled=true");
        }
        List<RuleProperties> rules = validation.rules();
        if (rules == null || rules.isEmpty()) {
            throw new InvalidMonitorConfigurationException(identifier, "validation.rules",
                    "must contain at least one rule when enabled=true");
        }
        for (int i = 0; i < rules.size(); i++) {
            RuleProperties rule = rules.get(i);
            String rulePath = "validation.rules[" + i + "]";
            if (rule.operator() == null) {
                throw new InvalidMonitorConfigurationException(identifier, rulePath + ".operator", "must not be blank");
            }
            if (isBlank(rule.jsonPath())) {
                throw new InvalidMonitorConfigurationException(identifier, rulePath + ".json-path", "must not be blank");
            }
            boolean hasCompare = rule.compare() != null;
            if (!hasCompare && rule.operator().requiresExpectedValue() && isBlank(rule.expectedValue())) {
                throw new InvalidMonitorConfigurationException(identifier, rulePath + ".expected-value",
                        "must not be blank for operator " + rule.operator());
            }
        }
    }

    private static String identifierFor(MonitorProperties monitor, int index) {
        if (monitor != null && monitor.id() != null && !monitor.id().isBlank()) {
            return monitor.id();
        }
        return "index=" + index;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isAbsoluteHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return uri.isAbsolute() && scheme != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
