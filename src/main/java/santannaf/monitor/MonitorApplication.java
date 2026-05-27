package santannaf.monitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan(basePackages = "santannaf.monitor.config")
public class MonitorApplication {
    static void main(String[] args) {
        SpringApplication.run(MonitorApplication.class, args);
    }
}
