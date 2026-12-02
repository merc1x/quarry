package ch.iselaj.quarry.evaluation;

import java.util.List;

public record EvaluationResponse(int depth, List<PositionEvaluation> evaluations) {

    public record PositionEvaluation(String fen, Integer centipawns, Integer mateIn, String bestMove,
                                     String engineVersion) {

        static PositionEvaluation from(Evaluation e) {
            return new PositionEvaluation(e.getFen(), e.getCentipawns(), e.getMateIn(), e.getBestMove(),
                    e.getEngineVersion());
        }
    }
}
