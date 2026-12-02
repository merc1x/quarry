package ch.iselaj.quarry.game;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.position.PgnParser;
import ch.iselaj.quarry.position.PositionRepository;
import ch.iselaj.quarry.position.PositionService;
import ch.iselaj.quarry.source.FakeGameSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GameImportServiceTest extends IntegrationTest {

    @Autowired
    GameRepository games;

    @Autowired
    PositionRepository positions;

    @Autowired
    PgnParser parser;

    @Autowired
    PositionService positionService;

    GameImportService importService;

    @BeforeEach
    void setUp() {
        positions.deleteAll();
        games.deleteAll();
        importService = new GameImportService(List.of(new FakeGameSource()), games, parser, positionService);
    }

    @Test
    void importsGamesAndExtractsPositions() {
        var result = importService.importGames("fake", "anyone", 10);

        assertThat(result.imported()).isEqualTo(2);
        assertThat(result.skipped()).isZero();
        assertThat(games.count()).isEqualTo(2);
        assertThat(positions.count()).isEqualTo(10);
    }

    @Test
    void skipsGamesThatAreAlreadyStored() {
        importService.importGames("fake", "anyone", 10);
        var second = importService.importGames("fake", "anyone", 10);

        assertThat(second.imported()).isZero();
        assertThat(second.skipped()).isEqualTo(2);
        assertThat(games.count()).isEqualTo(2);
    }

    @Test
    void fillsMetadataFromPgnTags() {
        importService.importGames("fake", "anyone", 10);

        var full = games.findAll().stream()
                .filter(g -> g.getExternalId().equals("game-1")).findFirst().orElseThrow();
        assertThat(full.getWhite()).isEqualTo("Alice");
        assertThat(full.getBlack()).isEqualTo("Bob");
        assertThat(full.getResult()).isEqualTo("1-0");
        assertThat(full.getPlayedAt()).isEqualTo(Instant.parse("2024-03-05T18:42:07Z"));
        assertThat(full.getEco()).isEqualTo("C60");
        assertThat(full.getTimeControl()).isEqualTo("180+2");
    }

    @Test
    void importsGameWithoutEcoAndFallsBackToDate() {
        importService.importGames("fake", "anyone", 10);

        var sparse = games.findAll().stream()
                .filter(g -> g.getExternalId().equals("game-2")).findFirst().orElseThrow();
        assertThat(sparse.getEco()).isNull();
        assertThat(sparse.getPlayedAt()).isEqualTo(Instant.parse("2023-11-20T00:00:00Z"));
        assertThat(sparse.getWhite()).isEqualTo("Bob");
        assertThat(sparse.getResult()).isEqualTo("0-1");
    }
}
