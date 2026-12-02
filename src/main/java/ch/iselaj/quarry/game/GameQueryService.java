package ch.iselaj.quarry.game;

import ch.iselaj.quarry.position.PositionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read side of the game package. Returns records, never entities. */
@Service
public class GameQueryService {

    private final GameRepository repository;
    private final PositionService positions;

    public GameQueryService(GameRepository repository, PositionService positions) {
        this.repository = repository;
        this.positions = positions;
    }

    /** Newest first. An unknown player is an empty list, not an error. */
    @Transactional(readOnly = true)
    public List<GameSummaryResponse> playerGames(String source, String username) {
        return repository.findByPlayer(source, username);
    }

    @Transactional(readOnly = true)
    public GameDetailResponse game(Long id) {
        var game = repository.findById(id).orElseThrow(() -> new GameNotFoundException(id));
        var moves = positions.movesOf(id).stream()
                .map(m -> new GameDetailResponse.Move(m.ply(), m.san(), m.uci(), m.fen()))
                .toList();

        return new GameDetailResponse(game.getId(), game.getSource(), game.getExternalId(),
                game.getPlayedAt(), game.getWhite(), game.getBlack(), game.getResult(),
                game.getEco(), game.getTimeControl(), game.getPgn(), moves);
    }

    /** The raw PGN of one game, for callers outside this package. */
    @Transactional(readOnly = true)
    public String pgn(Long id) {
        return repository.findById(id).map(Game::getPgn).orElseThrow(() -> new GameNotFoundException(id));
    }
}
