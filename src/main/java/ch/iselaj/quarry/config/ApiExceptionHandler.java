package ch.iselaj.quarry.config;

import ch.iselaj.quarry.game.GameNotFoundException;
import ch.iselaj.quarry.game.UnknownSourceException;
import ch.iselaj.quarry.source.PlayerNotFoundException;
import ch.iselaj.quarry.source.UpstreamRateLimitedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns every exception into {@link ApiErrorResponse}. Details go to the log,
 * never to the caller: no stack traces, no SQL.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> invalidBody(MethodArgumentNotValidException e) {
        var message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .sorted()
                .findFirst()
                .orElse("invalid request");
        return error(HttpStatus.BAD_REQUEST, message);
    }

    /** Malformed JSON, wrong types and unknown enum values all end up here. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> unreadableBody(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "malformed request body");
    }

    /** Constraints on path and query parameters, e.g. depth out of range. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiErrorResponse> invalidParameter(HandlerMethodValidationException e) {
        var message = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> result.getMethodParameter().getParameterName() + " "
                                + error.getDefaultMessage()))
                .sorted()
                .findFirst()
                .orElse("invalid request");
        return error(HttpStatus.BAD_REQUEST, message);
    }

    /** A path or query parameter that cannot be converted, e.g. /api/games/abc. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorResponse> wrongType(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, e.getName() + " is not valid");
    }

    @ExceptionHandler(GameNotFoundException.class)
    ResponseEntity<ApiErrorResponse> gameNotFound(GameNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(UnknownSourceException.class)
    ResponseEntity<ApiErrorResponse> unknownSource(UnknownSourceException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(PlayerNotFoundException.class)
    ResponseEntity<ApiErrorResponse> playerNotFound(PlayerNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(UpstreamRateLimitedException.class)
    ResponseEntity<ApiErrorResponse> rateLimited(UpstreamRateLimitedException e) {
        log.warn(e.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> unexpected(Exception e) {
        // Spring's own MVC exceptions (wrong method, unknown path, wrong
        // content type) already know their status, keep it instead of 500.
        if (e instanceof ErrorResponse springError) {
            var status = springError.getStatusCode();
            return error(status, reason(status));
        }
        log.error("unhandled exception", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "internal error");
    }

    private static String reason(HttpStatusCode status) {
        var resolved = HttpStatus.resolve(status.value());
        return resolved != null ? resolved.getReasonPhrase().toLowerCase() : "request failed";
    }

    private static ResponseEntity<ApiErrorResponse> error(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(status.value(), message));
    }
}
