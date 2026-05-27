package santannaf.monitor.dataproviders.catalog;

import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import santannaf.monitor.config.BusinessMonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.MonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.RequestProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ScheduleProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ValidationProperties;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSchedule;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.exceptions.InvalidMonitorConfigurationException;
import santannaf.monitor.providers.FindMonitorDefinitionProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
        RequestProperties request = monitor.request();
        HttpRequestDefinition httpRequest = request == null
                ? new HttpRequestDefinition(null, null, 0, 0)
                : new HttpRequestDefinition(request.method(), request.url(),
                request.connectTimeoutMillis(), request.readTimeoutMillis());
        ValidationProperties validation = monitor.validation();
        ValidationRule rule = validation == null
                ? new ValidationRule(0, null, null, null)
                : new ValidationRule(validation.expectedHttpStatus(), validation.jsonPath(),
                validation.operator(), validation.expectedValue());
        return new MonitorDefinition(
                monitor.id(),
                monitor.team(),
                monitor.name(),
                monitor.description(),
                monitor.enabled(),
                monitor.severity(),
                monitorSchedule,
                httpRequest,
                rule);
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
            validateRequest(monitor, identifier);
            validateValidation(monitor, identifier);
            if (monitor.enabled()) {
                validateEnabled(monitor, identifier);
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

    private static void validateRequest(MonitorProperties monitor, String identifier) {
        RequestProperties request = monitor.request();
        if (request == null) {
            if (monitor.enabled()) {
                throw new InvalidMonitorConfigurationException(identifier, "request",
                        "must be provided when enabled=true");
            }
            return;
        }
        if (request.method() != null && !request.method().isBlank() && !"GET".equalsIgnoreCase(request.method())) {
            throw new InvalidMonitorConfigurationException(identifier, "request.method",
                    "only GET is supported in the MVP");
        }
    }

    private static void validateValidation(MonitorProperties monitor, String identifier) {
        ValidationProperties validation = monitor.validation();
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
    }

    private static void validateEnabled(MonitorProperties monitor, String identifier) {
        if (monitor.schedule() == null || isBlank(monitor.schedule().cron())) {
            throw new InvalidMonitorConfigurationException(identifier, "schedule.cron",
                    "must not be blank when enabled=true");
        }
        if (!CronExpression.isValidExpression(monitor.schedule().cron())) {
            throw new InvalidMonitorConfigurationException(identifier, "schedule.cron",
                    "invalid Spring cron expression: '" + monitor.schedule().cron() + "'");
        }
        RequestProperties request = monitor.request();
        if (request == null || isBlank(request.url())) {
            throw new InvalidMonitorConfigurationException(identifier, "request.url",
                    "must not be blank when enabled=true");
        }
        if (!isAbsoluteHttpUrl(request.url())) {
            throw new InvalidMonitorConfigurationException(identifier, "request.url",
                    "must be an absolute http or https URL");
        }
        if (request.method() == null || !"GET".equalsIgnoreCase(request.method())) {
            throw new InvalidMonitorConfigurationException(identifier, "request.method", "must be GET");
        }
        if (request.connectTimeoutMillis() <= 0) {
            throw new InvalidMonitorConfigurationException(identifier, "request.connect-timeout-millis",
                    "must be greater than zero");
        }
        if (request.readTimeoutMillis() <= 0) {
            throw new InvalidMonitorConfigurationException(identifier, "request.read-timeout-millis",
                    "must be greater than zero");
        }
        ValidationProperties validation = monitor.validation();
        if (validation == null) {
            throw new InvalidMonitorConfigurationException(identifier, "validation",
                    "must be provided when enabled=true");
        }
        if (validation.operator() == null) {
            throw new InvalidMonitorConfigurationException(identifier, "validation.operator", "must not be blank");
        }
        if (isBlank(validation.jsonPath())) {
            throw new InvalidMonitorConfigurationException(identifier, "validation.json-path", "must not be blank");
        }
        if (validation.operator().requiresExpectedValue() && isBlank(validation.expectedValue())) {
            throw new InvalidMonitorConfigurationException(identifier, "validation.expected-value",
                    "must not be blank for operator " + validation.operator());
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
