package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class SchedulerConfigVirtualThreadsTest {

    @Test
    void monitorTaskSchedulerReturnsSimpleAsyncTaskScheduler() {
        SchedulerConfig config = new SchedulerConfig();

        TaskScheduler scheduler = config.monitorTaskScheduler();

        assertThat(scheduler).isInstanceOf(SimpleAsyncTaskScheduler.class);
    }

    @Test
    void monitorTaskSchedulerRunsTasksOnVirtualThreadsWithPrefix() throws InterruptedException {
        SchedulerConfig config = new SchedulerConfig();
        TaskScheduler scheduler = config.monitorTaskScheduler();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean wasVirtual = new AtomicBoolean(false);
        AtomicReference<String> threadName = new AtomicReference<>("");

        scheduler.schedule(() -> {
            wasVirtual.set(Thread.currentThread().isVirtual());
            threadName.set(Thread.currentThread().getName());
            latch.countDown();
        }, Instant.now());

        assertThat(latch.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(wasVirtual.get()).isTrue();
        assertThat(threadName.get()).startsWith("business-monitor-vt-");
    }
}
