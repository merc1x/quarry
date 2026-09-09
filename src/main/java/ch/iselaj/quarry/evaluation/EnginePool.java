package ch.iselaj.quarry.evaluation;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * A fixed set of long-lived Stockfish processes.
 *
 * Stockfish is CPU-bound, so the pool is sized to the number of cores.
 * Callers borrow an engine, use it, and return it. Borrowing blocks while
 * every engine is busy, which is what keeps the machine from being
 * oversubscribed.
 */
@Component
public class EnginePool implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(EnginePool.class);

    private final BlockingQueue<StockfishEngine> available;
    private final List<StockfishEngine> all;

    public EnginePool(@Value("${quarry.engine.path}") String executable,
                      @Value("${quarry.engine.pool-size:0}") int configuredSize) {

        var size = configuredSize > 0 ? configuredSize : Runtime.getRuntime().availableProcessors();

        this.available = new ArrayBlockingQueue<>(size);
        this.all = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            var engine = new StockfishEngine(executable);
            all.add(engine);
            available.add(engine);
        }

        log.info("started {} engine processes ({})", size, all.getFirst().version());
    }

    /**
     * Runs the given work on a borrowed engine, blocking until one is free.
     */
    public <T> T withEngine(EngineTask<T> task) {
        StockfishEngine engine;
        try {
            engine = available.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for an engine", e);
        }

        try {
            return task.run(engine);
        } finally {
            available.add(engine);
        }
    }

    public int size() {
        return all.size();
    }

    @Override
    @PreDestroy
    public void close() {
        all.forEach(StockfishEngine::close);
        log.info("stopped {} engine processes", all.size());
    }

    @FunctionalInterface
    public interface EngineTask<T> {
        T run(StockfishEngine engine);
    }
}