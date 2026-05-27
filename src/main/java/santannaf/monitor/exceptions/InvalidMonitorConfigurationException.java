package santannaf.monitor.exceptions;

public class InvalidMonitorConfigurationException extends RuntimeException {

    private final String monitorIdentifier;
    private final String propertyName;

    public InvalidMonitorConfigurationException(String monitorIdentifier, String propertyName, String reason) {
        super(buildMessage(monitorIdentifier, propertyName, reason));
        this.monitorIdentifier = monitorIdentifier;
        this.propertyName = propertyName;
    }

    public String monitorIdentifier() {
        return monitorIdentifier;
    }

    public String propertyName() {
        return propertyName;
    }

    private static String buildMessage(String monitorIdentifier, String propertyName, String reason) {
        return "Invalid monitor configuration [monitor=" + monitorIdentifier
                + ", property=" + propertyName + "]: " + reason;
    }
}
