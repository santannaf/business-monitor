package santannaf.monitor.entities;

public record ValidationOutcome(boolean success, String message) {

    public static ValidationOutcome ok(String message) {
        return new ValidationOutcome(true, message);
    }

    public static ValidationOutcome failure(String message) {
        return new ValidationOutcome(false, message);
    }
}
