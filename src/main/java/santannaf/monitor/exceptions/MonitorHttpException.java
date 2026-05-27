package santannaf.monitor.exceptions;

public class MonitorHttpException extends RuntimeException {

    public MonitorHttpException(String message) {
        super(message);
    }

    public MonitorHttpException(String message, Throwable cause) {
        super(message, cause);
    }
}
