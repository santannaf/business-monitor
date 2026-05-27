package santannaf.monitor.dataproviders.catalog;

import org.junit.jupiter.api.Test;
import santannaf.monitor.config.BusinessMonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.CompareProperties;
import santannaf.monitor.config.BusinessMonitorProperties.DashboardProperties;
import santannaf.monitor.config.BusinessMonitorProperties.MonitorProperties;
import santannaf.monitor.config.BusinessMonitorProperties.RequestProperties;
import santannaf.monitor.config.BusinessMonitorProperties.RuleProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ScheduleProperties;
import santannaf.monitor.config.BusinessMonitorProperties.SchedulerProperties;
import santannaf.monitor.config.BusinessMonitorProperties.ValidationPlanProperties;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.exceptions.InvalidMonitorConfigurationException;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropertiesMonitorDefinitionsDataProviderTest {

    @Test
    void findAllReturnsAllDefinitionsFromProperties() {
        BusinessMonitorProperties props = propertiesWith(validMonitor("m1"), validMonitor("m2"));

        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(props);

        List<MonitorDefinition> result = provider.findAll();
        assertThat(result).hasSize(2);
        assertThat(result).extracting(MonitorDefinition::id).containsExactly("m1", "m2");
    }

    @Test
    void findEnabledReturnsOnlyEnabledDefinitions() {
        MonitorProperties enabled = validMonitor("m1");
        MonitorProperties disabled = new MonitorProperties(
                "m2", "Team", "Name", "Desc", false, MonitorSeverity.URGENT,
                new ScheduleProperties(null),
                List.of(),
                null);
        BusinessMonitorProperties props = propertiesWith(enabled, disabled);

        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(props);

        List<MonitorDefinition> result = provider.findEnabled();
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().id()).isEqualTo("m1");
    }

    @Test
    void findByIdReturnsMatchingDefinition() {
        BusinessMonitorProperties props = propertiesWith(validMonitor("m1"));

        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(props);

        Optional<MonitorDefinition> result = provider.findById("m1");
        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo("m1");
    }

    @Test
    void findByIdReturnsEmptyWhenIdMissing() {
        BusinessMonitorProperties props = propertiesWith(validMonitor("m1"));

        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(props);

        assertThat(provider.findById("missing")).isEmpty();
    }

    @Test
    void mapsRequestsToDefinitionsPreservingOrder() {
        MonitorProperties monitor = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(
                        new RequestProperties("one", "GET", "http://localhost:9090/a", 1000, 2000),
                        new RequestProperties("two", "GET", "http://localhost:9090/b", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("one", "$.x", ValidationOperator.EQUALS, "1", null, null))));
        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(
                propertiesWith(monitor));

        MonitorDefinition definition = provider.findById("m1").orElseThrow();
        assertThat(definition.requests()).extracting("id").containsExactly("one", "two");
    }

    @Test
    void appliesDefaultSourceFromFirstRequestWhenRuleSourceBlank() {
        MonitorProperties monitor = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(new RequestProperties("primary", "GET", "http://localhost:9090/a", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties(null, "$.x", ValidationOperator.EQUALS, "1", null, null))));
        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(
                propertiesWith(monitor));

        MonitorDefinition definition = provider.findById("m1").orElseThrow();
        assertThat(definition.validation().rules().getFirst().source()).isEqualTo("primary");
    }

    @Test
    void constructorRejectsDuplicateRequestIds() {
        MonitorProperties broken = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(
                        new RequestProperties("dup", "GET", "http://localhost:9090/a", 1000, 2000),
                        new RequestProperties("dup", "GET", "http://localhost:9090/b", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("dup", "$.x", ValidationOperator.EQUALS, "1", null, null))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("duplicate request id");
    }

    @Test
    void constructorRejectsRuleSourceReferencingUnknownRequest() {
        MonitorProperties broken = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(new RequestProperties("primary", "GET", "http://localhost:9090/a", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("ghost", "$.x", ValidationOperator.EQUALS, "1", null, null))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("unknown request id 'ghost'");
    }

    @Test
    void constructorRejectsRuleWithBothExpectedValueAndCompare() {
        MonitorProperties broken = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(
                        new RequestProperties("one", "GET", "http://localhost:9090/a", 1000, 2000),
                        new RequestProperties("two", "GET", "http://localhost:9090/b", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("one", "$.x", ValidationOperator.EQUALS, "1", null,
                                new CompareProperties("two", "$.y")))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("expected-value and compare");
    }

    @Test
    void constructorRejectsCompareReferencingUnknownRequest() {
        MonitorProperties broken = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(new RequestProperties("primary", "GET", "http://localhost:9090/a", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("primary", "$.x", ValidationOperator.EQUALS, null, null,
                                new CompareProperties("ghost", "$.y")))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("unknown request id 'ghost'");
    }

    @Test
    void constructorRejectsDuplicateIds() {
        BusinessMonitorProperties props = propertiesWith(validMonitor("dup"), validMonitor("dup"));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(props))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("dup");
    }

    @Test
    void constructorRejectsBlankRequestId() {
        MonitorProperties broken = new MonitorProperties(
                "m1", "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(new RequestProperties("", "GET", "http://localhost:9090/a", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties(null, "$.x", ValidationOperator.EQUALS, "1", null, null))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining(".id");
    }

    @Test
    void constructorRejectsInvalidCronOnEnabledMonitor() {
        MonitorProperties broken = withCron(validMonitor("m1"), "not-a-cron");

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("schedule.cron");
    }

    @Test
    void constructorRejectsMissingUrlOnEnabledMonitor() {
        MonitorProperties broken = withRequestUrl(validMonitor("m1"), "");

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining(".url");
    }

    @Test
    void constructorRejectsNonGetMethod() {
        MonitorProperties broken = withRequestMethod(validMonitor("m1"), "POST");

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining(".method");
    }

    @Test
    void constructorRejectsZeroConnectTimeout() {
        MonitorProperties broken = withRequestTimeouts(validMonitor("m1"), 0, 1000);

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("connect-timeout");
    }

    @Test
    void constructorRejectsZeroReadTimeout() {
        MonitorProperties broken = withRequestTimeouts(validMonitor("m1"), 1000, 0);

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("read-timeout");
    }

    @Test
    void constructorRejectsHttpStatusOutOfRange() {
        MonitorProperties brokenLow = withValidation(validMonitor("m1"),
                new ValidationPlanProperties(99, List.of(
                        new RuleProperties("primary", "$.x", ValidationOperator.EQUALS, "1", null, null))));
        MonitorProperties brokenHigh = withValidation(validMonitor("m2"),
                new ValidationPlanProperties(600, List.of(
                        new RuleProperties("primary", "$.x", ValidationOperator.EQUALS, "1", null, null))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(brokenLow)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("expected-http-status");
        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(brokenHigh)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("expected-http-status");
    }

    @Test
    void constructorRejectsMissingExpectedValueWhenOperatorRequires() {
        MonitorProperties broken = withValidation(validMonitor("m1"),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("primary", "$.x", ValidationOperator.EQUALS, null, null, null))));

        assertThatThrownBy(() -> new PropertiesMonitorDefinitionsDataProvider(propertiesWith(broken)))
                .isInstanceOf(InvalidMonitorConfigurationException.class)
                .hasMessageContaining("expected-value");
    }

    @Test
    void constructorAcceptsExistsWithoutExpectedValue() {
        MonitorProperties existsMonitor = withValidation(validMonitor("m1"),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("primary", "$.x", ValidationOperator.EXISTS, null, null, null))));

        PropertiesMonitorDefinitionsDataProvider provider =
                new PropertiesMonitorDefinitionsDataProvider(propertiesWith(existsMonitor));

        assertThat(provider.findAll()).hasSize(1);
    }

    @Test
    void constructorAcceptsDisabledMonitorWithoutCron() {
        MonitorProperties disabled = new MonitorProperties(
                "m1", "Team", "Name", "Desc", false, MonitorSeverity.ALERT,
                new ScheduleProperties(null),
                List.of(),
                null);

        PropertiesMonitorDefinitionsDataProvider provider =
                new PropertiesMonitorDefinitionsDataProvider(propertiesWith(disabled));

        assertThat(provider.findAll()).hasSize(1);
        assertThat(provider.findEnabled()).isEmpty();
    }

    @Test
    void usesSchedulerTimeZoneInDefinitions() {
        BusinessMonitorProperties props = propertiesWith(validMonitor("m1"));

        PropertiesMonitorDefinitionsDataProvider provider = new PropertiesMonitorDefinitionsDataProvider(props);

        MonitorDefinition definition = provider.findById("m1").orElseThrow();
        assertThat(definition.schedule().timeZone()).isEqualTo(ZoneId.of("UTC"));
    }

    private static BusinessMonitorProperties propertiesWith(MonitorProperties... monitors) {
        return new BusinessMonitorProperties(
                new DashboardProperties("Business Monitor", 60),
                new SchedulerProperties(ZoneId.of("UTC")),
                List.of(monitors));
    }

    private static MonitorProperties validMonitor(String id) {
        return new MonitorProperties(
                id, "Team", "Name", "Desc", true, MonitorSeverity.URGENT,
                new ScheduleProperties("0 * * * * *"),
                List.of(new RequestProperties("primary", "GET", "http://localhost:9090/path", 1000, 2000)),
                new ValidationPlanProperties(200, List.of(
                        new RuleProperties("primary", "$.status", ValidationOperator.EQUALS, "OK", null, null))));
    }

    private static MonitorProperties withCron(MonitorProperties base, String cron) {
        return new MonitorProperties(base.id(), base.team(), base.name(), base.description(),
                base.enabled(), base.severity(), new ScheduleProperties(cron), base.requests(), base.validation());
    }

    private static MonitorProperties withRequestUrl(MonitorProperties base, String url) {
        RequestProperties old = base.requests().getFirst();
        RequestProperties replaced = new RequestProperties(old.id(), old.method(), url,
                old.connectTimeoutMillis(), old.readTimeoutMillis());
        return new MonitorProperties(base.id(), base.team(), base.name(), base.description(),
                base.enabled(), base.severity(), base.schedule(), List.of(replaced), base.validation());
    }

    private static MonitorProperties withRequestMethod(MonitorProperties base, String method) {
        RequestProperties old = base.requests().getFirst();
        RequestProperties replaced = new RequestProperties(old.id(), method, old.url(),
                old.connectTimeoutMillis(), old.readTimeoutMillis());
        return new MonitorProperties(base.id(), base.team(), base.name(), base.description(),
                base.enabled(), base.severity(), base.schedule(), List.of(replaced), base.validation());
    }

    private static MonitorProperties withRequestTimeouts(MonitorProperties base, int connect, int read) {
        RequestProperties old = base.requests().getFirst();
        RequestProperties replaced = new RequestProperties(old.id(), old.method(), old.url(), connect, read);
        return new MonitorProperties(base.id(), base.team(), base.name(), base.description(),
                base.enabled(), base.severity(), base.schedule(), List.of(replaced), base.validation());
    }

    private static MonitorProperties withValidation(MonitorProperties base, ValidationPlanProperties validation) {
        return new MonitorProperties(base.id(), base.team(), base.name(), base.description(),
                base.enabled(), base.severity(), base.schedule(), base.requests(), validation);
    }
}
