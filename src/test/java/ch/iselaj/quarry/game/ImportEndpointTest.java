package ch.iselaj.quarry.game;

import ch.iselaj.quarry.IntegrationTest;
import ch.iselaj.quarry.position.PositionRepository;
import ch.iselaj.quarry.source.FakeGameSource;
import ch.iselaj.quarry.source.GameSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The import endpoint end to end: HTTP, service, Postgres in a container. */
@AutoConfigureMockMvc
class ImportEndpointTest extends IntegrationTest {

    private static final String BODY = """
            {"source":"fake","username":"anyone","max":5}""";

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
    GameRepository games;

    @Autowired
    PositionRepository positions;

    @BeforeEach
    void setUp() {
        positions.deleteAll();
        games.deleteAll();
    }

    @Test
    void importsOnceThenSkips() throws Exception {
        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2))
                .andExpect(jsonPath("$.skipped").value(0));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(0))
                .andExpect(jsonPath("$.skipped").value(2));

        assertThat(games.count()).isEqualTo(2);
    }
}
