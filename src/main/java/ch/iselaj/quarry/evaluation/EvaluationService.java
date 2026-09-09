package ch.iselaj.quarry.evaluation;

import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;

@Service
public class EvaluationService {

    private final EvaluationRepository repository;
    private final EnginePool pool;

    public EvaluationService(EvaluationRepository repository, EnginePool pool) {
        this.repository = repository;
        this.pool = pool;
    }

    /**
     * Returns the stored evaluation for this position and depth, running the
     * engine only when the position has not been evaluated before.
     */
    public Evaluation evaluate(String fen, int depth) {
        return repository.findByFenAndDepth(fen, depth)
                .orElseGet(() -> repository.save(runEngine(fen, depth)));
    }

        /**
     * Evaluates many positions, distributing the work across the pool.
     * One virtual thread per position, but the pool caps how many engines
     * actually run at once.
     */
    public List<Evaluation> evaluateAll(List<String> fens, int depth) {
        var distinct = fens.stream().distinct().toList();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = distinct.stream()
                    .map(fen -> executor.submit(() -> evaluate(fen, depth)))
                    .toList();

            var results = new ArrayList<Evaluation>(futures.size());
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while evaluating positions", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Evaluation failed", e.getCause());
        }
    }

    private Evaluation runEngine(String fen, int depth) {
        var result = pool.withEngine(engine -> engine.evaluate(fen, depth));
        return new Evaluation(
                result.fen(),
                result.depth(),
                result.centipawns(),
                result.mateIn(),
                result.bestMove(),
                result.engineVersion());
    }
    
}