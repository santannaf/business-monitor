package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
        locations = "classpath:application-monitor-it.properties",
        properties = {
                "business-monitor.scheduler.time-zone=Europe/London",
                "wiremock.base-url=http://localhost:1"
        }
)
class ClockTimezonePropagationIT {

    @Autowired
    private Clock clock;

    @Test
    void clockReportsCustomZone() {
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Europe/London"));
    }

    @Test
    void clockInstantRemainsAbsolute() {
        Instant fromConfigured = clock.instant();
        Instant fromUtc = Clock.systemUTC().instant();
        assertThat(Math.abs(fromConfigured.toEpochMilli() - fromUtc.toEpochMilli())).isLessThan(1000L);
    }
}
