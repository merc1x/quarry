package ch.iselaj.quarry.game;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class GameController {

    private final GameImportService importService;
    private final GameQueryService queryService;

    public GameController(GameImportService importService, GameQueryService queryService) {
        this.importService = importService;
        this.queryService = queryService;
    }

    @Operation(summary = "Import a player's games from a source")
    @PostMapping("/imports")
    public ImportResponse importGames(@Valid @RequestBody ImportRequest request) {
        var result = importService.importGames(request.source(), request.username(), request.max());
        return new ImportResponse(request.source(), request.username(), result.imported(), result.skipped());
    }

    @Operation(summary = "List a player's games, newest first")
    @GetMapping("/players/{source}/{username}/games")
    public List<GameSummaryResponse> playerGames(@PathVariable String source, @PathVariable String username) {
        return queryService.playerGames(source, username);
    }

    @Operation(summary = "Get one game with its PGN and moves")
    @GetMapping("/games/{id}")
    public GameDetailResponse game(@PathVariable Long id) {
        return queryService.game(id);
    }
}
