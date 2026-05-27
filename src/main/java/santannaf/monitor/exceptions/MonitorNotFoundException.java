package santannaf.monitor.exceptions;

public class MonitorNotFoundException extends RuntimeException {

    private final String monitorId;

    public MonitorNotFoundException(String monitorId) {
        super("Monitor not found: " + monitorId);
        this.monitorId = monitorId;
    }

    public String monitorId() {
        return monitorId;
    }
}
