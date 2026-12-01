package ch.iselaj.quarry.evaluation;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;

/**
 * A single Stockfish process spoken to over UCI.
 * Not thread-safe. One instance owns one process and must be closed.
 */
public class StockfishEngine implements AutoCloseable {

    private final Process process;
    private final BufferedWriter in;
    private final BufferedReader out;
    private final String version;

    public StockfishEngine(String executable) {
        try {
            this.process = new ProcessBuilder(executable)
                    .redirectErrorStream(true)
                    .start();
            this.in = new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));
            this.out = new BufferedReader(new InputStreamReader(process.getInputStream()));
            this.version = handshake();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not start engine at " + executable, e);
        }
    }

    public String version() {
        return version;
    }

    

    public EngineEvaluation evaluate(String fen, int depth) {
        send("position fen " + fen);
        send("go depth " + depth);

        Integer centipawns = null;
        Integer mateIn = null;
        String bestMove = null;

        String line;
        while ((line = read()) != null) {
            if (line.startsWith("info ") && line.contains(" score ")) {
                var score = parseScore(line);
                centipawns = score.centipawns();
                mateIn = score.mateIn();
            } else if (line.startsWith("bestmove ")) {
                bestMove = line.split("\\s+")[1];
                break;
            }
        }

        if (bestMove == null) {
            throw new IllegalStateException("Engine did not return a best move");
        }

                // The engine reports from the side to move. Everything in quarry is
        // stored from White's point of view, so flip when Black is to move.
        if (blackToMove(fen)) {
            centipawns = centipawns == null ? null : -centipawns;
            mateIn = mateIn == null ? null : -mateIn;
        }

        return new EngineEvaluation(fen, depth, centipawns, mateIn, bestMove, version);
    }

    private Score parseScore(String line) {
        var parts = line.split("\\s+");
        for (int i = 0; i < parts.length - 2; i++) {
            if (parts[i].equals("score")) {
                var value = Integer.parseInt(parts[i + 2]);
                return parts[i + 1].equals("mate")
                        ? new Score(null, value)
                        : new Score(value, null);
            }
        }
        return new Score(null, null);
    }

    private String handshake() {
        send("uci");
        String name = "unknown";
        String line;
        while ((line = read()) != null) {
            if (line.startsWith("id name ")) {
                name = line.substring("id name ".length());
            } else if (line.equals("uciok")) {
                return name;
            }
        }
        throw new IllegalStateException("Engine did not complete the UCI handshake");
    }

    private void send(String command) {
        try {
            in.write(command);
            in.newLine();
            in.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String read() {
        try {
            return out.readLine();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private boolean blackToMove(String fen) {
        var parts = fen.split("\\s+");
        return parts.length > 1 && parts[1].equals("b");
    }

    @Override
    public void close() {
        try {
            send("quit");
        } catch (RuntimeException ignored) {
            // process may already be gone
        }
        process.destroy();
    }

    private record Score(Integer centipawns, Integer mateIn) {
    }

    public record EngineEvaluation(String fen, int depth, Integer centipawns,
                                   Integer mateIn, String bestMove, String engineVersion) {
    }
}