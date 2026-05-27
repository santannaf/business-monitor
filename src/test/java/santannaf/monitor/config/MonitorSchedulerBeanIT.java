package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
        locations = "classpath:application-monitor-it.properties",
        properties = "wiremock.base-url=http://localhost:1"
)
class MonitorSchedulerBeanIT {

    @Autowired
    private TaskScheduler monitorTaskScheduler;

    @Test
    void contextProvidesSimpleAsyncTaskScheduler() {
        assertThat(monitorTaskScheduler).isInstanceOf(SimpleAsyncTaskScheduler.class);
    }
}
