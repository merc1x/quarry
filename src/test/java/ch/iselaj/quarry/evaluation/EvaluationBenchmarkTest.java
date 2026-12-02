package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.position.PgnParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;

@EnabledIfEnvironmentVariable(named = "QUARRY_BENCHMARK", matches = "true")
class EvaluationBenchmarkTest extends IntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(EvaluationBenchmarkTest.class);

    private static final String GAME = """
            [Event "Benchmark"]
            [White "A"]
            [Black "B"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5
            7. Bb3 d6 8. c3 O-O 9. h3 Nb8 10. d4 Nbd7 11. Nbd2 Bb7 12. Bc2 Re8
            13. Nf1 Bf8 14. Ng3 g6 15. a4 c5 16. d5 c4 17. Bg5 h6 18. Be3 Nc5
            19. Qd2 h5 20. Bg5 Be7 1-0
            """;

    @Autowired
    EvaluationService service;

    @Autowired
    PgnParser parser;

    @Autowired
    EvaluationRepository repository;

    @BeforeEach
    void clearCache() {
        repository.deleteAll();
    }

    @Test
    void measuresSequentialEvaluation() {
        var positions = parser.parse(GAME).moves();
        var depth = 16;

        var start = Instant.now();
        for (var position : positions) {
            service.evaluate(position.fen(), depth);
        }
        var elapsed = Duration.between(start, Instant.now());

        log.info("sequential: {} positions at depth {} in {} ms, {} ms per position",
                positions.size(),
                depth,
                elapsed.toMillis(),
                elapsed.toMillis() / positions.size());
    }

    @Test
    void measuresParallelEvaluation() {
        var fens = parser.parse(GAME).moves().stream().map(m -> m.fen()).toList();
        var depth = 16;

        var start = Instant.now();
        service.evaluateAll(fens, depth);
        var elapsed = Duration.between(start, Instant.now());

        log.info("parallel: {} positions at depth {} in {} ms, {} ms per position",
                fens.size(),
                depth,
                elapsed.toMillis(),
                elapsed.toMillis() / fens.size());
    }
}