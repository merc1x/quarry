package ch.iselaj.quarry.source.chesscom;

import ch.iselaj.quarry.source.GameSource;
import ch.iselaj.quarry.source.PlayerNotFoundException;
import ch.iselaj.quarry.source.RawGame;
import ch.iselaj.quarry.source.UpstreamRateLimitedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Games from the Chess.com published-data API. Chess.com serves one JSON
 * document per player and month, so this walks the monthly archives from the
 * newest backwards, strictly one request after the other.
 */
@Component
public class ChessComGameSource implements GameSource {

    private static final Logger log = LoggerFactory.getLogger(ChessComGameSource.class);
    private static final Duration RATE_LIMIT_BACKOFF = Duration.ofSeconds(60);

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * URL to the last response seen for it. Past months never change, so a
     * repeat import is answered with 304s. Unbounded on purpose: it lives as
     * long as the process and only grows with the players imported.
     */
    private final Map<String, CachedResponse> etagCache = new ConcurrentHashMap<>();

    private final String baseUrl;
    private final String userAgent;
    private final Duration rateLimitBackoff;

    /**
     * The User-Agent should carry contact details. Set them with the
     * environment variable QUARRY_CHESSCOM_USER_AGENT, never in a committed file.
     */
    @Autowired
    public ChessComGameSource(
            @Value("${quarry.chesscom.base-url:https://api.chess.com/pub}") String baseUrl,
            @Value("${quarry.chesscom.user-agent:quarry/0.1 (+https://github.com/merc1x/quarry)}") String userAgent) {
        this(baseUrl, userAgent, RATE_LIMIT_BACKOFF);
    }

    ChessComGameSource(String baseUrl, String userAgent, Duration rateLimitBackoff) {
        this.baseUrl = baseUrl;
        this.userAgent = userAgent;
        this.rateLimitBackoff = rateLimitBackoff;
    }

    @Override
    public String name() {
        return "chesscom";
    }

    /**
     * Newest {@code max} standard games, newest first. The archive list is
     * read up front, the months only when the stream reaches them: flatMap
     * calls the mapper once per month and limit stops pulling as soon as
     * {@code max} games have passed, so older months are never requested.
     */
    @Override
    public Stream<RawGame> fetchGames(String username, int max) {
        // Chess.com answers 301 for a mixed-case name and HttpClient does not follow redirects.
        var player = username.toLowerCase(Locale.ROOT);
        var months = archiveMonths(player, username);

        return months.reversed().stream()
                .flatMap(month -> fetchMonth(player, month).reversed().stream())
                .limit(max);
    }

    /** The archive list as "yyyy/MM" paths, oldest first like Chess.com returns it. */
    private List<String> archiveMonths(String player, String username) {
        var response = get(baseUrl + "/player/" + player + "/games/archives");
        if (response.status() == 404) {
            throw new PlayerNotFoundException(name(), username);
        }
        requireOk(response, "archive list of " + player);

        var months = new ArrayList<String>();
        for (var url : parse(response.body()).path("archives")) {
            // Keep only "yyyy/MM" and build the month URL ourselves, so every
            // request goes to the configured base URL and nowhere else.
            var parts = url.asString().split("/");
            months.add(parts[parts.length - 2] + "/" + parts[parts.length - 1]);
        }
        return months;
    }

    /** One month of standard games, oldest first. */
    private List<RawGame> fetchMonth(String player, String month) {
        var response = get(baseUrl + "/player/" + player + "/games/" + month);
        requireOk(response, "games of " + player + " in " + month);

        var games = new ArrayList<RawGame>();
        for (var game : parse(response.body()).path("games")) {
            var pgn = game.path("pgn").asString("");
            // The parser and the engine assume standard chess, variants are skipped.
            if (!"chess".equals(game.path("rules").asString("")) || pgn.isBlank()) {
                continue;
            }
            games.add(new RawGame(game.path("uuid").asString(), pgn));
        }
        return games;
    }

    /** GET with the ETag cache and one backoff on 429. */
    private Response get(String url) {
        var response = sendWithEtag(url);
        if (response.status() == 429) {
            log.warn("Rate limited by Chess.com, backing off for {}", rateLimitBackoff);
            sleep(rateLimitBackoff);
            response = sendWithEtag(url);
        }
        if (response.status() == 429) {
            throw new UpstreamRateLimitedException(name());
        }
        return response;
    }

    private Response sendWithEtag(String url) {
        var cached = etagCache.get(url);

        var request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .timeout(Duration.ofMinutes(1))
                .GET();
        if (cached != null) {
            request.header("If-None-Match", cached.etag());
        }

        var response = send(request.build());

        if (response.statusCode() == 304 && cached != null) {
            return new Response(200, cached.body());
        }
        if (response.statusCode() == 200) {
            response.headers().firstValue("ETag")
                    .ifPresent(etag -> etagCache.put(url, new CachedResponse(etag, response.body())));
        }
        return new Response(response.statusCode(), response.body());
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling Chess.com", e);
        }
    }

    private void requireOk(Response response, String what) {
        if (response.status() != 200) {
            throw new IllegalStateException("Chess.com returned " + response.status() + " for " + what);
        }
    }

    private JsonNode parse(String body) {
        try {
            return mapper.readTree(body);
        } catch (JacksonException e) {
            throw new IllegalStateException("Malformed JSON from Chess.com", e);
        }
    }

    private void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during rate limit backoff", e);
        }
    }

    private record Response(int status, String body) {
    }

    private record CachedResponse(String etag, String body) {
    }
}
