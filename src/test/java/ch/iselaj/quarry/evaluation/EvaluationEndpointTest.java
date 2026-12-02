package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.game.GameImportService;
import ch.iselaj.quarry.game.GameRepository;
import ch.iselaj.quarry.position.PositionRepository;
import ch.iselaj.quarry.source.FakeGameSource;
import ch.iselaj.quarry.source.GameSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Engine-backed endpoints end to end. Skipped without QUARRY_STOCKFISH_PATH, like the other engine tests. */
@EnabledIfEnvironmentVariable(named = "QUARRY_STOCKFISH_PATH", matches = ".+")
@AutoConfigureMockMvc
class EvaluationEndpointTest extends IntegrationTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @TestConfiguration
    static class FakeSourceConfig {
        @Bean
        GameSource fakeGameSource() {
            return new FakeGameSource();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    GameImportService importService;

    @Autowired
    GameRepository games;

    @Autowired
    PositionRepository positions;

    @Autowired
    EvaluationRepository evaluations;

    @BeforeEach
    void setUp() {
        evaluations.deleteAll();
        positions.deleteAll();
        games.deleteAll();
    }

    @Test
    void analysisEvaluatesOnceThenServesFromCache() throws Exception {
        importService.importGames("fake", "anyone", 1);
        var id = games.findAll().getFirst().getId();

        // start position + 5 plies, all uncached
        mvc.perform(get("/api/games/{id}/analysis", id).param("depth", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(6))
                .andExpect(jsonPath("$.moves.length()").value(5))
                .andExpect(jsonPath("$.moves[0].side").value("white"))
                .andExpect(jsonPath("$.moves[1].side").value("black"))
                .andExpect(jsonPath("$.moves[0].loss").isNumber());

        mvc.perform(get("/api/games/{id}/analysis", id).param("depth", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(0));
    }

    @Test
    void evaluationsCollapseDuplicates() throws Exception {
        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fens\":[\"" + START + "\",\"" + START + "\"],\"depth\":8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depth").value(8))
                .andExpect(jsonPath("$.evaluations.length()").value(1))
                .andExpect(jsonPath("$.evaluations[0].bestMove").isString());
    }
}
