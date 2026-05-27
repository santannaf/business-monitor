package santannaf.monitor.dataproviders.repository.inmemory;

import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorExecutionResult;
import santannaf.monitor.entities.MonitorStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryMonitorStateDataProviderTest {

    @Test
    void findByIdReturnsEmptyWhenUnknown() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();

        Optional<MonitorCurrentState> result = provider.findById("missing");

        assertThat(result).isEmpty();
    }

    @Test
    void initializeAwaitingPopulatesStateWithAwaitingFlag() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();

        provider.initializeAwaiting("m1");

        Optional<MonitorCurrentState> result = provider.findById("m1");
        assertThat(result).isPresent();
        MonitorCurrentState state = result.get();
        assertThat(state.monitorId()).isEqualTo("m1");
        assertThat(state.awaitingFirstExecution()).isTrue();
        assertThat(state.status()).isNull();
    }

    @Test
    void initializeAwaitingDoesNotOverwriteExistingResult() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();
        provider.initializeAwaiting("m1");
        provider.update(MonitorExecutionResult.ok("m1", Instant.parse("2026-05-01T10:00:00Z"), 42L, "ok"));

        provider.initializeAwaiting("m1");

        MonitorCurrentState state = provider.findById("m1").orElseThrow();
        assertThat(state.awaitingFirstExecution()).isFalse();
        assertThat(state.status()).isEqualTo(MonitorStatus.OK);
        assertThat(state.message()).isEqualTo("ok");
    }

    @Test
    void updateReplacesAwaitingWithExecutionResult() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();
        provider.initializeAwaiting("m1");
        Instant executedAt = Instant.parse("2026-05-01T10:00:00Z");

        provider.update(MonitorExecutionResult.ok("m1", executedAt, 123L, "all good"));

        MonitorCurrentState state = provider.findById("m1").orElseThrow();
        assertThat(state.awaitingFirstExecution()).isFalse();
        assertThat(state.status()).isEqualTo(MonitorStatus.OK);
        assertThat(state.lastExecutionAt()).isEqualTo(executedAt);
        assertThat(state.durationMillis()).isEqualTo(123L);
        assertThat(state.message()).isEqualTo("all good");
    }

    @Test
    void updateOverwritesPreviousResult() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();
        provider.update(MonitorExecutionResult.ok("m1", Instant.parse("2026-05-01T10:00:00Z"), 100L, "first"));

        provider.update(MonitorExecutionResult.notOk(
                "m1", Instant.parse("2026-05-01T11:00:00Z"), 200L, "unexpected http status: 500", "boom"));

        MonitorCurrentState state = provider.findById("m1").orElseThrow();
        assertThat(state.status()).isEqualTo(MonitorStatus.NOT_OK);
        assertThat(state.message()).isEqualTo("unexpected http status: 500");
        assertThat(state.errorMessage()).isEqualTo("boom");
        assertThat(state.durationMillis()).isEqualTo(200L);
    }

    @Test
    void findAllReturnsAllRegisteredStates() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();
        provider.initializeAwaiting("m1");
        provider.initializeAwaiting("m2");

        List<MonitorCurrentState> all = provider.findAll();

        assertThat(all).hasSize(2);
        assertThat(all).extracting(MonitorCurrentState::monitorId).containsExactlyInAnyOrder("m1", "m2");
    }

    @Test
    void findAllReturnsImmutableSnapshot() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();
        provider.initializeAwaiting("m1");

        List<MonitorCurrentState> snapshot = provider.findAll();

        assertThatThrownBy(() -> snapshot.add(MonitorCurrentState.awaiting("other")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void updateForUnknownMonitorStoresStateWithoutThrowing() {
        InMemoryMonitorStateDataProvider provider = new InMemoryMonitorStateDataProvider();

        provider.update(MonitorExecutionResult.ok("m1", Instant.parse("2026-05-01T10:00:00Z"), 1L, "ok"));

        assertThat(provider.findById("m1")).isPresent();
    }
}
