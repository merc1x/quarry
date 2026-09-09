package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "QUARRY_STOCKFISH_PATH", matches = ".+")
class EvaluationServiceTest extends IntegrationTest {

    private static final String START_POSITION =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Autowired
    EvaluationService service;

    @Autowired
    EvaluationRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void storesTheEvaluationOnFirstCall() {
        var result = service.evaluate(START_POSITION, 10);

        assertThat(result.getId()).isNotNull();
        assertThat(result.getBestMove()).hasSize(4);
        assertThat(repository.count()).isOne();
    }

    @Test
    void servesRepeatedCallsFromTheCache() {
        var first = service.evaluate(START_POSITION, 10);
        var second = service.evaluate(START_POSITION, 10);

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(repository.count()).isOne();
    }
}
