package santannaf.monitor.exceptions;

public class MonitorHttpTimeoutException extends MonitorHttpException {

    public MonitorHttpTimeoutException(String message) {
        super(message);
    }

    public MonitorHttpTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
