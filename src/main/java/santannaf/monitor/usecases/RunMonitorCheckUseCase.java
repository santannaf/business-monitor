package santannaf.monitor.usecases;

import jakarta.inject.Named;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import santannaf.monitor.entities.HttpResponseSnapshot;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorExecutionResult;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.exceptions.MonitorHttpConnectionException;
import santannaf.monitor.exceptions.MonitorHttpException;
import santannaf.monitor.exceptions.MonitorHttpTimeoutException;
import santannaf.monitor.providers.ExecuteHttpMonitorProvider;
import santannaf.monitor.providers.UpdateMonitorStateProvider;
import santannaf.monitor.providers.ValidateJsonPayloadProvider;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Named
public class RunMonitorCheckUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunMonitorCheckUseCase.class);

    private final ExecuteHttpMonitorProvider httpProvider;
    private final ValidateJsonPayloadProvider validatorProvider;
    private final UpdateMonitorStateProvider stateUpdater;
    private final Clock clock;

    public RunMonitorCheckUseCase(ExecuteHttpMonitorProvider httpProvider,
                                  ValidateJsonPayloadProvider validatorProvider,
                                  UpdateMonitorStateProvider stateUpdater,
                                  Clock clock) {
        this.httpProvider = httpProvider;
        this.validatorProvider = validatorProvider;
        this.stateUpdater = stateUpdater;
        this.clock = clock;
    }

    public MonitorExecutionResult execute(MonitorDefinition definition) {
        Instant start = clock.instant();
        HttpResponseSnapshot snapshot;
        try {
            snapshot = httpProvider.execute(definition.request());
        } catch (MonitorHttpTimeoutException e) {
            return record(definition, start, "request timed out", "timeout");
        } catch (MonitorHttpConnectionException e) {
            return record(definition, start, "connection refused", "connection");
        } catch (MonitorHttpException e) {
            return record(definition, start, "http request failed", "http");
        } catch (Throwable t) {
            log.warn("Unexpected error executing monitor {}", definition.id(), t);
            return record(definition, start, "unexpected error", "unexpected");
        }

        long durationMillis = elapsedMillis(start);
        int expectedStatus = definition.validation().expectedHttpStatus();
        if (snapshot.status() != expectedStatus) {
            return finishAsNotOk(definition, start, durationMillis,
                    "unexpected http status: " + snapshot.status(), "status");
        }

        ValidationOutcome outcome;
        try {
            outcome = validatorProvider.validate(snapshot.body(), definition.validation());
        } catch (Throwable t) {
            log.warn("Unexpected error validating payload for monitor {}", definition.id(), t);
            return record(definition, start, "unexpected error", "unexpected");
        }

        if (outcome.success()) {
            return finishAsOk(definition, start, durationMillis, outcome.message());
        }
        return finishAsNotOk(definition, start, durationMillis, outcome.message(), "validation");
    }

    private MonitorExecutionResult finishAsOk(MonitorDefinition definition, Instant start,
                                              long durationMillis, String message) {
        MonitorExecutionResult result = MonitorExecutionResult.ok(definition.id(), start, durationMillis, message);
        stateUpdater.update(result);
        log.info("Monitor {} succeeded in {}ms", definition.id(), durationMillis);
        return result;
    }

    private MonitorExecutionResult finishAsNotOk(MonitorDefinition definition, Instant start,
                                                 long durationMillis, String message, String errorMessage) {
        MonitorExecutionResult result = MonitorExecutionResult.notOk(
                definition.id(), start, durationMillis, message, errorMessage);
        stateUpdater.update(result);
        log.warn("Monitor {} failed in {}ms: {}", definition.id(), durationMillis, message);
        return result;
    }

    private MonitorExecutionResult record(MonitorDefinition definition, Instant start,
                                          String message, String errorMessage) {
        long durationMillis = elapsedMillis(start);
        return finishAsNotOk(definition, start, durationMillis, message, errorMessage);
    }

    private long elapsedMillis(Instant start) {
        return Duration.between(start, clock.instant()).toMillis();
    }
}
