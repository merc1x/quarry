package ch.iselaj.quarry.source.chesscom;

import ch.iselaj.quarry.source.PlayerNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Against a local fake server, never the real Chess.com. */
class ChessComGameSourceTest {

    private static final String ARCHIVES = "/pub/player/hikaru/games/archives";
    private static final String DECEMBER = "/pub/player/hikaru/games/2026/12";
    private static final String NOVEMBER = "/pub/player/hikaru/games/2026/11";
    private static final String OCTOBER = "/pub/player/hikaru/games/2026/10";

    FakeChessComServer server;
    ChessComGameSource source;

    @BeforeEach
    void setUp() {
        server = new FakeChessComServer();
        source = new ChessComGameSource(server.baseUrl(), "quarry-test", Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    @Test
    void newestFirstAcrossMonthsAndStopsBeforeTheOldestMonth() {
        var ids = fetchIds("hikaru", 4);

        assertThat(ids).containsExactly(
                "7cd5b622-edda-11f1-84fb-4826e401000f", "dec-daily-0001", // December, last to first
                "nov-0003", "nov-0002");                                  // then November
        assertThat(server.paths()).containsExactly(ARCHIVES, DECEMBER, NOVEMBER);
        assertThat(server.paths()).doesNotContain(OCTOBER);
    }

    @Test
    void stopsAfterTheNewestMonthWhenItIsEnough() {
        fetchIds("hikaru", 2);

        assertThat(server.paths()).containsExactly(ARCHIVES, DECEMBER);
    }

    @Test
    void skipsVariantsAndGamesWithoutPgn() {
        // December newest first is: live game, no-pgn game, chess960 game, daily game.
        // Without skipping, the second id would be the game without a PGN.
        var ids = fetchIds("hikaru", 2);

        assertThat(ids).containsExactly("7cd5b622-edda-11f1-84fb-4826e401000f", "dec-daily-0001");
    }

    @Test
    void requestsTheUsernameInLowercase() {
        var ids = fetchIds("HiKaRu", 1);

        assertThat(ids).hasSize(1);
        assertThat(server.paths()).allMatch(path -> path.startsWith("/pub/player/hikaru/"));
    }

    @Test
    void unknownPlayerThrowsPlayerNotFound() {
        assertThatThrownBy(() -> source.fetchGames("nobody", 5))
                .isInstanceOf(PlayerNotFoundException.class)
                .hasMessage("chesscom has no player called 'nobody'");
    }

    @Test
    void secondFetchRevalidatesWithEtagAndUses304() {
        var first = fetchIds("hikaru", 2);
        server.reset();

        var second = fetchIds("hikaru", 2);

        assertThat(second).isEqualTo(first);
        assertThat(server.seen()).hasSize(2).allSatisfy(request -> {
            assertThat(request.ifNoneMatch()).isNotNull();
            assertThat(request.status()).isEqualTo(304);
        });
    }

    /** Consumes through iterator(), the same way GameImportService does. */
    private List<String> fetchIds(String username, int max) {
        var ids = new ArrayList<String>();
        try (var games = source.fetchGames(username, max)) {
            games.iterator().forEachRemaining(game -> ids.add(game.externalId()));
        }
        return ids;
    }
}
