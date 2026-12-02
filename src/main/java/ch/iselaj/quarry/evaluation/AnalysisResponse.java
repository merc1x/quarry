package ch.iselaj.quarry.evaluation;

import java.util.List;

/**
 * The engine's verdict on every half-move of one game. All numbers are
 * centipawns from White's point of view, clamped to +/-1000, with mate
 * scores mapped to +/-1000.
 */
public record AnalysisResponse(Long gameId, int depth, int pending, List<Move> moves) {

    public record Move(int ply, String san, String uci, String side, int evalBefore, int evalAfter,
                       int loss, String bestMove) {
    }
}
