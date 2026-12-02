package ch.iselaj.quarry.evaluation;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class EvaluationController {

    private final EvaluationService evaluationService;
    private final AnalysisService analysisService;

    public EvaluationController(EvaluationService evaluationService, AnalysisService analysisService) {
        this.evaluationService = evaluationService;
        this.analysisService = analysisService;
    }

    @Operation(summary = "Engine evaluation of every half-move of a game")
    @GetMapping("/games/{id}/analysis")
    public AnalysisResponse analysis(
            @PathVariable Long id,
            @RequestParam(defaultValue = "16")
            @Min(value = 8, message = "must be between 8 and 24")
            @Max(value = 24, message = "must be between 8 and 24") int depth) {
        return analysisService.analyse(id, depth);
    }

    @Operation(summary = "Evaluate a batch of positions, duplicates collapse")
    @PostMapping("/evaluations")
    public EvaluationResponse evaluate(@Valid @RequestBody EvaluationRequest request) {
        var evaluations = evaluationService.evaluateAll(request.fens(), request.depth()).stream()
                .map(EvaluationResponse.PositionEvaluation::from)
                .toList();
        return new EvaluationResponse(request.depth(), evaluations);
    }
}
