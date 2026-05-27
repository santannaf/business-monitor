package santannaf.monitor.entrypoint.controller.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import santannaf.monitor.entrypoint.controller.api.dto.ApiErrorResponse;
import santannaf.monitor.exceptions.MonitorNotFoundException;

@RestControllerAdvice
public class MonitorErrorAdvice {

    private static final Logger log = LoggerFactory.getLogger(MonitorErrorAdvice.class);

    @ExceptionHandler(MonitorNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(MonitorNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse("MONITOR_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(RuntimeException exception) {
        log.warn("Unexpected error handling request", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiErrorResponse("INTERNAL_ERROR", "internal error"));
    }
}
