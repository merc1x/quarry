package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.position.PgnParser.ParsedMove;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The arithmetic only, no engine and no database. */
class AnalysisServiceTest {

    // Only the side-to-move field matters for the arithmetic.
    private static final String W0 = "start w - - 0 1";
    private static final String B1 = "after-1 b - - 0 1";
    private static final String W2 = "after-2 w - - 0 2";

    @Test
    void lossIsFromTheMoversPointOfView() {
        var byFen = Map.of(
                W0, cp(W0, 20, "e2e4"),
                B1, cp(B1, -30, "d7d5"),   // White's move dropped 50
                W2, cp(W2, 100, "g1f3"));  // Black's move dropped 130 for Black

        var moves = AnalysisService.analyseMoves(W0, List.of(
                new ParsedMove(0, B1, "e4", "e2e4"),
                new ParsedMove(1, W2, "e5", "e7e5")), byFen);

        assertThat(moves.get(0).side()).isEqualTo("white");
        assertThat(moves.get(0).evalBefore()).isEqualTo(20);
        assertThat(moves.get(0).evalAfter()).isEqualTo(-30);
        assertThat(moves.get(0).loss()).isEqualTo(50);
        assertThat(moves.get(0).bestMove()).isEqualTo("e2e4");

        assertThat(moves.get(1).side()).isEqualTo("black");
        assertThat(moves.get(1).loss()).isEqualTo(130);
        assertThat(moves.get(1).bestMove()).isEqualTo("d7d5");
    }

    @Test
    void negativeLossIsClampedToZero() {
        var byFen = Map.of(W0, cp(W0, 20, "e2e4"), B1, cp(B1, 35, "e7e5"));

        var moves = AnalysisService.analyseMoves(W0, List.of(new ParsedMove(0, B1, "e4", "e2e4")), byFen);

        assertThat(moves.getFirst().loss()).isZero();
    }

    @Test
    void mateAndLargeScoresAreCappedAt1000() {
        assertThat(AnalysisService.score(mate(W0, 3))).isEqualTo(1000);
        assertThat(AnalysisService.score(mate(W0, -2))).isEqualTo(-1000);
        assertThat(AnalysisService.score(cp(W0, 1500, "e2e4"))).isEqualTo(1000);
        assertThat(AnalysisService.score(cp(W0, -2400, "e2e4"))).isEqualTo(-1000);
    }

    @Test
    void mateZeroMeansTheSideToMoveIsMated() {
        assertThat(AnalysisService.score(mate(B1, 0))).isEqualTo(1000);
        assertThat(AnalysisService.score(mate(W2, 0))).isEqualTo(-1000);
    }

    private static Evaluation cp(String fen, int centipawns, String bestMove) {
        return new Evaluation(fen, 16, centipawns, null, bestMove, "test");
    }

    private static Evaluation mate(String fen, int mateIn) {
        return new Evaluation(fen, 16, null, mateIn, "(none)", "test");
    }
}
