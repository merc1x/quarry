package ch.iselaj.quarry.game;

import ch.iselaj.quarry.source.PlayerNotFoundException;
import ch.iselaj.quarry.source.UpstreamRateLimitedException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GameController.class)
class GameControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GameImportService importService;

    @MockitoBean
    GameQueryService queryService;

    @Test
    void playerGamesAreMappedWithoutPgn() throws Exception {
        when(queryService.playerGames("lichess", "AnishGiri")).thenReturn(List.of(
                new GameSummaryResponse(14L, "lichess", "L3w9ik4A", Instant.parse("2026-09-02T13:11:32Z"),
                        "molecularchemist285", "AnishGiri", "0-1", "B23", "60+0", 62)));

        mvc.perform(get("/api/players/lichess/AnishGiri/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(14))
                .andExpect(jsonPath("$[0].externalId").value("L3w9ik4A"))
                .andExpect(jsonPath("$[0].playedAt").value("2026-09-02T13:11:32Z"))
                .andExpect(jsonPath("$[0].black").value("AnishGiri"))
                .andExpect(jsonPath("$[0].timeControl").value("60+0"))
                .andExpect(jsonPath("$[0].plies").value(62))
                .andExpect(jsonPath("$[0].pgn").doesNotExist());
    }

    @Test
    void unknownPlayerIsEmptyListNot404() throws Exception {
        when(queryService.playerGames("lichess", "nobody")).thenReturn(List.of());

        mvc.perform(get("/api/players/lichess/nobody/games"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void gameDetailIncludesPgnAndMoves() throws Exception {
        when(queryService.game(14L)).thenReturn(new GameDetailResponse(14L, "lichess", "L3w9ik4A", null,
                "a", "b", "0-1", null, "60+0", "[Event \"x\"]\n\n1. e4 0-1",
                List.of(new GameDetailResponse.Move(0, "e4", "e2e4", "fen-after-e4"))));

        mvc.perform(get("/api/games/14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pgn").value(containsString("1. e4")))
                .andExpect(jsonPath("$.moves[0].ply").value(0))
                .andExpect(jsonPath("$.moves[0].san").value("e4"))
                .andExpect(jsonPath("$.moves[0].uci").value("e2e4"))
                .andExpect(jsonPath("$.moves[0].fen").value("fen-after-e4"));
    }

    @Test
    void unknownGameIs404() throws Exception {
        when(queryService.game(99L)).thenThrow(new GameNotFoundException(99L));

        mvc.perform(get("/api/games/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("game 99 not found"));
    }

    @Test
    void nonNumericGameIdIs400() throws Exception {
        mvc.perform(get("/api/games/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("id is not valid"));
    }

    @Test
    void importReturnsCountsAndDefaultsMaxTo20() throws Exception {
        when(importService.importGames("lichess", "AnishGiri", 20))
                .thenReturn(new GameImportService.ImportResult(18, 2));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":"AnishGiri"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("lichess"))
                .andExpect(jsonPath("$.username").value("AnishGiri"))
                .andExpect(jsonPath("$.imported").value(18))
                .andExpect(jsonPath("$.skipped").value(2));

        verify(importService).importGames("lichess", "AnishGiri", 20);
    }

    @Test
    void maxOutOfRangeIs400WithMessage() throws Exception {
        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":"AnishGiri","max":2001}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("max must be between 1 and 2000"));
    }

    @Test
    void blankUsernameIs400() throws Exception {
        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":" "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("username must not be blank"));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("malformed request body"));
    }

    @Test
    void unknownSourceIs400() throws Exception {
        when(importService.importGames(anyString(), anyString(), anyInt()))
                .thenThrow(new UnknownSourceException("fide", List.of("lichess")));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"fide","username":"AnishGiri"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("unknown source 'fide'")));
    }

    @Test
    void upstreamRateLimitIs503() throws Exception {
        when(importService.importGames(anyString(), anyString(), anyInt()))
                .thenThrow(new UpstreamRateLimitedException("lichess"));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":"AnishGiri"}"""))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("lichess is rate limiting us, try again later"));
    }

    @Test
    void unknownPlayerIs404() throws Exception {
        when(importService.importGames(anyString(), anyString(), anyInt()))
                .thenThrow(new PlayerNotFoundException("lichess", "nobody"));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":"nobody"}"""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("lichess has no player called 'nobody'"));
    }

    @Test
    void unexpectedFailureIs500WithoutDetails() throws Exception {
        when(importService.importGames(anyString(), anyString(), anyInt()))
                .thenThrow(new IllegalStateException("select * from games where secret"));

        mvc.perform(post("/api/imports").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"source":"lichess","username":"AnishGiri"}"""))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("internal error"))
                .andExpect(content().string(not(containsString("select"))));
    }
}
