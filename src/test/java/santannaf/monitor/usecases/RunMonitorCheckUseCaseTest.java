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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
        when(validatorProvider.validate(any(), any())).thenReturn(ValidationOutcome.ok("values match"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.OK);
        assertThat(result.durationMillis()).isEqualTo(123L);
        assertThat(result.message()).isEqualTo("values match");
        assertThat(result.errorMessage()).isNull();
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkWhenHttpStatusDiffers() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenReturn(new HttpResponseSnapshot(500, "{}"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("unexpected http status: 500");
        verify(validatorProvider, never()).validate(any(), any());
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkOnTimeout() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpTimeoutException("timeout"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("request timed out");
        assertThat(result.errorMessage()).isEqualTo("timeout");
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkOnConnectionError() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpConnectionException("refused"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("connection refused");
        assertThat(result.errorMessage()).isEqualTo("connection");
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkOnGenericHttpException() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new MonitorHttpException("boom"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("http request failed");
        assertThat(result.errorMessage()).isEqualTo("http");
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkWhenValidatorFails() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenReturn(new HttpResponseSnapshot(200, "{\"status\":\"FAIL\"}"));
        when(validatorProvider.validate(any(), any())).thenReturn(ValidationOutcome.failure("expected 'OK' but found 'FAIL'"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("expected 'OK' but found 'FAIL'");
        verify(stateUpdater).update(result);
    }

    @Test
    void executeReturnsNotOkOnUnexpectedThrowable() {
        MonitorDefinition definition = sampleDefinition();
        when(httpProvider.execute(any())).thenThrow(new RuntimeException("boom"));

        MonitorExecutionResult result = useCase.execute(definition);

        assertThat(result.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(result.message()).isEqualTo("unexpected error");
        verify(stateUpdater).update(result);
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
                new HttpRequestDefinition("GET", "http://localhost:9090/x", 1000, 1000),
                new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK")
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
