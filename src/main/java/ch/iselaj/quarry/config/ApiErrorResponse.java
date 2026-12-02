package ch.iselaj.quarry.config;

/** The one error body every endpoint returns. */
public record ApiErrorResponse(int status, String error) {
}
