package ch.iselaj.quarry.source.chesscom;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Serves the recorded files under src/test/resources/chesscom/ in place of
 * api.chess.com, with ETags, and remembers every request it saw. Anything
 * not mapped, including an unknown player, answers 404 like Chess.com does.
 */
public class FakeChessComServer implements AutoCloseable {

    private static final Map<String, String> FILES = Map.of(
            "/pub/player/hikaru/games/archives", "archives.json",
            "/pub/player/hikaru/games/2026/12", "2026-12.json",
            "/pub/player/hikaru/games/2026/11", "2026-11.json");

    public record SeenRequest(String path, String ifNoneMatch, int status) {
    }

    private final HttpServer server;
    private final List<SeenRequest> seen = new CopyOnWriteArrayList<>();

    public FakeChessComServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", this::handle);
        server.start();
    }

    public String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort() + "/pub";
    }

    public List<SeenRequest> seen() {
        return List.copyOf(seen);
    }

    public List<String> paths() {
        return seen.stream().map(SeenRequest::path).toList();
    }

    public void reset() {
        seen.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        var path = exchange.getRequestURI().getPath();
        var ifNoneMatch = exchange.getRequestHeaders().getFirst("If-None-Match");
        var file = FILES.get(path);

        int status;
        byte[] body = new byte[0];
        if (file == null) {
            status = 404;
        } else {
            var etag = "\"" + file + "\"";
            exchange.getResponseHeaders().add("ETag", etag);
            if (etag.equals(ifNoneMatch)) {
                status = 304;
            } else {
                status = 200;
                body = read(file);
            }
        }
        seen.add(new SeenRequest(path, ifNoneMatch, status));

        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
        exchange.close();
    }

    private static byte[] read(String file) throws IOException {
        try (var in = FakeChessComServer.class.getResourceAsStream("/chesscom/" + file)) {
            if (in == null) {
                throw new IllegalStateException("missing test resource chesscom/" + file);
            }
            return in.readAllBytes();
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
