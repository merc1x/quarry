package ch.iselaj.quarry.game;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Body of POST /api/imports. Whether {@code source} names a registered
 * GameSource is checked by the service, the annotations only check shape.
 * Messages are explicit so the response does not depend on the server locale.
 */
public record ImportRequest(
        @NotBlank(message = "must not be blank") String source,
        @NotBlank(message = "must not be blank") String username,
        @Min(value = 1, message = "must be between 1 and 2000")
        @Max(value = 2000, message = "must be between 1 and 2000") Integer max) {

    static final int DEFAULT_MAX = 20;

    public ImportRequest {
        if (max == null) {
            max = DEFAULT_MAX;
        }
    }
}
