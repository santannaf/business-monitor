package santannaf.monitor.usecases;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.HttpResponseSnapshot;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorExecutionResult;
import santannaf.monitor.entities.MonitorSchedule;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.exceptions.MonitorHttpConnectionException;
import santannaf.monitor.exceptions.MonitorHttpException;
import santannaf.monitor.exceptions.MonitorHttpTimeoutException;
import santannaf.monitor.providers.ExecuteHttpMonitorProvider;
import santannaf.monitor.providers.UpdateMonitorStateProvider;
import santannaf.monitor.providers.ValidateJsonPayloadProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RunMonitorCheckUseCaseTest {

    private ExecuteHttpMonitorProvider httpProvider;
    private ValidateJsonPayloadProvider validatorProvider;
    private UpdateMonitorStateProvider stateUpdater;
    private RunMonitorCheckUseCase useCase;

    @BeforeEach
    void setUp() {
        httpProvider = mock(ExecuteHttpMonitorProvider.class);
        validatorProvider = mock(ValidateJsonPayloadProvider.class);
        stateUpdater = mock(UpdateMonitorStateProvider.class);
        TickingClock clock = new TickingClock(Instant.parse("2026-05-01T10:00:00Z"), 123L);
        useCase = new RunMonitorCheckUseCase(httpProvider, validatorProvider, stateUpdater, clock);
    }

    @Test
    void executeReturnsOkWhenHttpAndValidationSucceed() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenReturn(new HttpResponseSnapshot(200, "{\"status\":\"OK\"}"));
        when(validatorProvider.validate(any(), any(), eq("primary")))
                .thenReturn(ValidationOutcome.ok("values match"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.OK);
        assertThat(result.durationMillis()).isEqualTo(123L);
        assertThat(result.message()).isEqualTo("values match");
        assertThat(result.errorMessage()).isNull();
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkWhenFirstRequestStatusDiffers() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenReturn(new HttpResponseSnapshot(500, "{}"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'primary' returned status 500, expected 200");
        verify(validatorProvider, never()).validate(any(), any(), any());
        verify(stateUpdater).update(result);
    }

    @Test
    void executeFailsOnSecondRequestWhenStatusDiverges() {
        MonitorDefinition definition = twoRequestDefinition();
        when(httpProvider.execute(argThat(r -> r != null && "primary".equals(r.id()))))
                .thenReturn(new HttpResponseSnapshot(200, "{\"a\":1}"));
        when(httpProvider.execute(argThat(r -> r != null && "secondary".equals(r.id()))))
                .thenReturn(new HttpResponseSnapshot(503, "{}"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'secondary' returned status 503");
        verify(validatorProvider, never()).validate(any(), any(), any());
    }

    @Test
    void executePropagatesDefaultSourceIdAndBodiesToValidator() {
        MonitorDefinition definition = twoRequestDefinition();
        when(httpProvider.execute(argThat(r -> r != null && "primary".equals(r.id()))))
                .thenReturn(new HttpResponseSnapshot(200, "{\"a\":1}"));
        when(httpProvider.execute(argThat(r -> r != null && "secondary".equals(r.id()))))
                .thenReturn(new HttpResponseSnapshot(200, "{\"b\":2}"));
        when(validatorProvider.validate(any(), any(), eq("primary")))
                .thenReturn(ValidationOutcome.ok("all rules passed"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.OK);
        verify(validatorProvider).validate(
                argThat(map -> map != null && "{\"a\":1}".equals(map.get("primary"))
                        && "{\"b\":2}".equals(map.get("secondary"))),
                any(),
                eq("primary"));
    }

    @Test
    void executeReturnsNotOkOnTimeoutWithRequestIdInMessage() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpTimeoutException("timeout"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'primary' timed out");
        assertThat(result.errorMessage()).isEqualTo("timeout");
    }

    @Test
    void executeReturnsNotOkOnConnectionError() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpConnectionException("refused"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'primary' connection refused");
        assertThat(result.errorMessage()).isEqualTo("connection");
    }

    @Test
    void executeReturnsNotOkOnGenericHttpException() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpException("boom"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'primary' http failed");
        assertThat(result.errorMessage()).isEqualTo("http");
    }

    @Test
    void executeReturnsNotOkWhenValidatorFails() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenReturn(new HttpResponseSnapshot(200, "{\"status\":\"FAIL\"}"));
        when(validatorProvider.validate(any(), any(), any()))
                .thenReturn(ValidationOutcome.failure("expected 'OK' but found 'FAIL'"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("expected 'OK' but found 'FAIL'");
    }

    @Test
    void executeReturnsNotOkOnUnexpectedThrowable() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new RuntimeException("boom"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).contains("request 'primary' unexpected error");
    }

    private MonitorDefinition sampleDefinition() {
        return new MonitorDefinition(
                "m1",
                "Team",
                "Name",
                "Desc",
                true,
                MonitorSeverity.URGENT,
                new MonitorSchedule("0 * * * * *", ZoneId.of("UTC")),
                List.of(new HttpRequestDefinition("primary", "GET", "http://localhost:9090/x", 1000, 1000)),
                new ValidationPlan(200, List.of(
                        new ValidationRule("primary", "$.status", ValidationOperator.EQUALS, "OK", null, null)))
        );
    }

    private MonitorDefinition twoRequestDefinition() {
        return new MonitorDefinition(
                "m2",
                "Team",
                "Two",
                "Desc",
                true,
                MonitorSeverity.URGENT,
                new MonitorSchedule("0 * * * * *", ZoneId.of("UTC")),
                List.of(
                        new HttpRequestDefinition("primary", "GET", "http://localhost:9090/x", 1000, 1000),
                        new HttpRequestDefinition("secondary", "GET", "http://localhost:9090/y", 1000, 1000)),
                new ValidationPlan(200, List.of(
                        new ValidationRule("primary", "$.a", ValidationOperator.EQUALS, "1", null, null)))
        );
    }

    static final class TickingClock extends Clock {

        private final Instant start;
        private final long stepMillis;
        private int tick;

        TickingClock(Instant start, long stepMillis) {
            this.start = start;
            this.stepMillis = stepMillis;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return tick++ == 0 ? start : start.plusMillis(stepMillis);
        }
    }
}
