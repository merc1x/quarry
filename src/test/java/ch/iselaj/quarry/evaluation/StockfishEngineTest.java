package ch.iselaj.quarry.evaluation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "QUARRY_STOCKFISH_PATH", matches = ".+")
class StockfishEngineTest {

    private static final String STOCKFISH = System.getenv("QUARRY_STOCKFISH_PATH");

    private static final String START_POSITION =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static final String MATE_IN_ONE =
            "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1";

    // White is a full rook up. Black to move, so the raw engine score is
    // negative from Black's side and must come back positive for White.
    private static final String WHITE_WINNING_BLACK_TO_MOVE =
            "6k1/5ppp/8/8/8/8/5PPP/R5K1 b - - 0 1";

    @Test
    void evaluatesTheStartingPosition() {
        try (var engine = new StockfishEngine(STOCKFISH)) {
            var result = engine.evaluate(START_POSITION, 12);

            assertThat(engine.version()).containsIgnoringCase("stockfish");
            assertThat(result.bestMove()).hasSize(4);
            assertThat(result.centipawns()).isNotNull();
            assertThat(result.mateIn()).isNull();
        }
    }

    @Test
    void reportsMateInsteadOfCentipawns() {
        try (var engine = new StockfishEngine(STOCKFISH)) {
            var result = engine.evaluate(MATE_IN_ONE, 12);

            assertThat(result.mateIn()).isNotNull();
        }
    }
    
    @Test
    void reportsScoresFromWhitesPointOfView() {
        try (var engine = new StockfishEngine(STOCKFISH)) {
            var result = engine.evaluate(WHITE_WINNING_BLACK_TO_MOVE, 12);

            assertThat(result.centipawns()).isPositive();
        }
    }
}
