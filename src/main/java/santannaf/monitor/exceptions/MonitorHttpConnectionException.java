package santannaf.monitor.exceptions;

public class MonitorHttpConnectionException extends MonitorHttpException {

    public MonitorHttpConnectionException(String message) {
        super(message);
    }

    public MonitorHttpConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
