package ch.iselaj.quarry.source.chesscom;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.game.Game;
import ch.iselaj.quarry.game.GameImportService;
import ch.iselaj.quarry.game.GameRepository;
import ch.iselaj.quarry.position.PositionRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** A Chess.com import end to end: fake Chess.com, real service, Postgres in a container. */
class ChessComImportTest extends IntegrationTest {

    static final FakeChessComServer CHESS_COM = new FakeChessComServer();

    @DynamicPropertySource
    static void chessComBaseUrl(DynamicPropertyRegistry registry) {
        registry.add("quarry.chesscom.base-url", CHESS_COM::baseUrl);
    }

    @AfterAll
    static void stopServer() {
        CHESS_COM.close();
    }

    @Autowired
    GameImportService importService;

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
    void importsChessComGamesWithMetadata() {
        var result = importService.importGames("chesscom", "Hikaru", 2);

        assertThat(result.imported()).isEqualTo(2);

        var live = byExternalId("7cd5b622-edda-11f1-84fb-4826e401000f");
        assertThat(live.getSource()).isEqualTo("chesscom");
        assertThat(live.getWhite()).isEqualTo("Hikaru");
        assertThat(live.getBlack()).isEqualTo("1e41-0");
        assertThat(live.getResult()).isEqualTo("1-0");
        assertThat(live.getEco()).isEqualTo("A13");
        assertThat(live.getTimeControl()).isEqualTo("180");
        assertThat(live.getPlayedAt()).isEqualTo(Instant.parse("2026-12-01T21:39:41Z"));

        // Daily time control is stored exactly as written.
        assertThat(byExternalId("dec-daily-0001").getTimeControl()).isEqualTo("1/86400");

        // The clock comments do not stop the parser: 5 plies + 6 plies.
        assertThat(positions.count()).isEqualTo(11);
    }

    private Game byExternalId(String externalId) {
        return games.findAll().stream()
                .filter(g -> g.getExternalId().equals(externalId))
                .findFirst()
                .orElseThrow();
    }
}
