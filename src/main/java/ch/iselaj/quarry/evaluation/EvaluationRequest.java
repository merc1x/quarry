package ch.iselaj.quarry.evaluation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Body of POST /api/evaluations. Messages are explicit so they do not depend on the server locale. */
public record EvaluationRequest(
        @NotNull(message = "must have between 1 and 500 entries")
        @Size(min = 1, max = 500, message = "must have between 1 and 500 entries")
        List<@NotBlank(message = "must not be blank") String> fens,
        @Min(value = 8, message = "must be between 8 and 24")
        @Max(value = 24, message = "must be between 8 and 24") Integer depth) {

    static final int DEFAULT_DEPTH = 16;

    public EvaluationRequest {
        if (depth == null) {
            depth = DEFAULT_DEPTH;
        }
    }
}
