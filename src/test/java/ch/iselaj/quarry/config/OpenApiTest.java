package ch.iselaj.quarry.config;

import ch.iselaj.quarry.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The Swagger UI is the demo, so its two entry points and all five endpoints must be there. */
@AutoConfigureMockMvc
class OpenApiTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void apiDocsListAllFiveEndpointsWithSummaries() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/imports'].post.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/players/{source}/{username}/games'].get.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/games/{id}'].get.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/games/{id}/analysis'].get.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/evaluations'].post.summary").isNotEmpty());
    }

    @Test
    void swaggerUiResponds() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }
}
