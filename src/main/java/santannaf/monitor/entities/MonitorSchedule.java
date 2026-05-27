package santannaf.monitor.entities;

import java.time.ZoneId;

public record MonitorSchedule(String cron, ZoneId timeZone) {
}
