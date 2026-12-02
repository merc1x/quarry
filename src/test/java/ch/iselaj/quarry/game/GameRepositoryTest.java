package ch.iselaj.quarry.game;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.position.Position;
import ch.iselaj.quarry.position.PositionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class GameRepositoryTest extends IntegrationTest {

    @Autowired
    GameRepository games;

    @Autowired
    PositionRepository positions;

    @BeforeEach
    void setUp() {
        positions.deleteAll();
        games.deleteAll();
    }

    @Test
    void findByPlayerIgnoresCaseAndColour() {
        games.save(game("lichess", "g1", "DrNykterstein", "someone", null));
        games.save(game("lichess", "g2", "other", "drnykterstein", null));
        games.save(game("lichess", "g3", "other", "someone", null));
        games.save(game("chesscom", "g4", "DrNykterstein", "someone", null));

        var found = games.findByPlayer("lichess", "DRNYKTERSTEIN");

        assertThat(found).extracting(GameSummaryResponse::externalId).containsExactlyInAnyOrder("g1", "g2");
    }

    @Test
    void findByPlayerIsNewestFirstWithPlyCount() {
        var older = games.save(game("lichess", "old", "me", "x", Instant.parse("2024-01-01T10:00:00Z")));
        games.save(game("lichess", "new", "x", "me", Instant.parse("2025-01-01T10:00:00Z")));
        games.save(game("lichess", "undated", "me", "x", null));
        positions.save(new Position(older.getId(), 0, "fen0", "e4", "e2e4"));
        positions.save(new Position(older.getId(), 1, "fen1", "e5", "e7e5"));

        var found = games.findByPlayer("lichess", "me");

        assertThat(found).extracting(GameSummaryResponse::externalId).containsExactly("new", "old", "undated");
        assertThat(found).extracting(GameSummaryResponse::plies).containsExactly(0L, 2L, 0L);
    }

    private static Game game(String source, String externalId, String white, String black, Instant playedAt) {
        var game = new Game(source, externalId, "1. e4 *");
        game.setWhite(white);
        game.setBlack(black);
        game.setPlayedAt(playedAt);
        return game;
    }
}
