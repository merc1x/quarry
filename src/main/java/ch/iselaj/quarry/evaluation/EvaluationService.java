package ch.iselaj.quarry.evaluation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EvaluationService {

    private final EvaluationRepository repository;
    private final String executable;

    public EvaluationService(EvaluationRepository repository,
                             @Value("${quarry.engine.path}") String executable) {
        this.repository = repository;
        this.executable = executable;
    }

    /**
     * Returns the stored evaluation for this position and depth, running the
     * engine only when the position has not been evaluated before.
     */
    public Evaluation evaluate(String fen, int depth) {
        return repository.findByFenAndDepth(fen, depth)
                .orElseGet(() -> repository.save(runEngine(fen, depth)));
    }

    private Evaluation runEngine(String fen, int depth) {
        try (var engine = new StockfishEngine(executable)) {
            var result = engine.evaluate(fen, depth);
            return new Evaluation(
                    result.fen(),
                    result.depth(),
                    result.centipawns(),
                    result.mateIn(),
                    result.bestMove(),
                    result.engineVersion());
        }
    }
}