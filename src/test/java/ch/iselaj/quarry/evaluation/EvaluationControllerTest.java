package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.game.GameNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EvaluationController.class)
class EvaluationControllerTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    EvaluationService evaluationService;

    @MockitoBean
    AnalysisService analysisService;

    @Test
    void analysisDefaultsToDepth16AndMapsMoves() throws Exception {
        when(analysisService.analyse(14L, 16)).thenReturn(new AnalysisResponse(14L, 16, 3, List.of(
                new AnalysisResponse.Move(0, "e4", "e2e4", "white", 20, 18, 2, "e2e4"))));

        mvc.perform(get("/api/games/14/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameId").value(14))
                .andExpect(jsonPath("$.depth").value(16))
                .andExpect(jsonPath("$.pending").value(3))
                .andExpect(jsonPath("$.moves[0].side").value("white"))
                .andExpect(jsonPath("$.moves[0].evalBefore").value(20))
                .andExpect(jsonPath("$.moves[0].evalAfter").value(18))
                .andExpect(jsonPath("$.moves[0].loss").value(2))
                .andExpect(jsonPath("$.moves[0].bestMove").value("e2e4"))
                .andExpect(jsonPath("$.moves[0].mateIn").doesNotExist());

        verify(analysisService).analyse(14L, 16);
    }

    @Test
    void analysisDepthOutOfRangeIs400() throws Exception {
        mvc.perform(get("/api/games/14/analysis").param("depth", "25"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("depth must be between 8 and 24"));

        verifyNoInteractions(analysisService);
    }

    @Test
    void analysisOfUnknownGameIs404() throws Exception {
        when(analysisService.analyse(anyLong(), anyInt())).thenThrow(new GameNotFoundException(99L));

        mvc.perform(get("/api/games/99/analysis"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("game 99 not found"));
    }

    @Test
    void evaluationsDefaultToDepth16AndMapFields() throws Exception {
        when(evaluationService.evaluateAll(List.of(START, START), 16)).thenReturn(List.of(
                new Evaluation(START, 16, 18, null, "e2e4", "Stockfish 17")));

        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fens\":[\"" + START + "\",\"" + START + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depth").value(16))
                .andExpect(jsonPath("$.evaluations.length()").value(1))
                .andExpect(jsonPath("$.evaluations[0].fen").value(START))
                .andExpect(jsonPath("$.evaluations[0].centipawns").value(18))
                .andExpect(jsonPath("$.evaluations[0].mateIn").isEmpty())
                .andExpect(jsonPath("$.evaluations[0].bestMove").value("e2e4"))
                .andExpect(jsonPath("$.evaluations[0].engineVersion").value("Stockfish 17"));
    }

    @Test
    void emptyFensIs400() throws Exception {
        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fens\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("fens must have between 1 and 500 entries"));
    }

    @Test
    void moreThan500FensIs400() throws Exception {
        var fens = String.join(",", Collections.nCopies(501, "\"" + START + "\""));

        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fens\":[" + fens + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("fens must have between 1 and 500 entries"));

        verifyNoInteractions(evaluationService);
    }

    @Test
    void evaluationDepthOutOfRangeIs400() throws Exception {
        mvc.perform(post("/api/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fens\":[\"" + START + "\"],\"depth\":7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("depth must be between 8 and 24"));
    }
}
