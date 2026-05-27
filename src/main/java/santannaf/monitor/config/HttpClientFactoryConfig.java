package santannaf.monitor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class HttpClientFactoryConfig {

    @Bean
    public Clock systemClock(BusinessMonitorProperties properties) {
        if (properties == null || properties.scheduler() == null) {
            return Clock.systemUTC();
        }
        ZoneId zone = properties.scheduler().timeZone();
        if (zone == null) return Clock.systemUTC();

        return Clock.system(zone);
    }
}
