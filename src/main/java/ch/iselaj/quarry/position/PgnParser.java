package ch.iselaj.quarry.position;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.game.Game;
import com.github.bhlangonijr.chesslib.pgn.PgnHolder;
import com.github.bhlangonijr.chesslib.pgn.PgnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class PgnParser {

    private static final DateTimeFormatter PGN_DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter PGN_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static final String STANDARD_START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    /**
     * Reads a single PGN and returns its header metadata together with
     * one entry per half-move. Games that start from a set-up position
     * are replayed from that position rather than from the standard
     * starting position.
     */
    public ParsedGame parse(String pgn) {
        var game = readSingleGame(pgn);
        var board = new Board();

        var startFen = game.getFen();
        if (startFen != null && !startFen.isBlank()) {
            board.loadFromFen(startFen);
        }

        var moves = new ArrayList<ParsedMove>();
        int ply = 0;

                for (var move : game.getHalfMoves()) {
            var san = move.getSan();
            var uci = move.toString();
            board.doMove(move);
            moves.add(new ParsedMove(ply++, board.getFen(), san, uci));
        }

        if (moves.isEmpty()) {
            throw new IllegalArgumentException("PGN contained no moves");
        }

        return new ParsedGame(readMeta(pgn), moves);
    }

    /**
     * Reads the tag pairs as written. chesslib's typed fields are lossy here:
     * a missing Result becomes ONGOING (indistinguishable from "*") and
     * TimeControl is rewritten into its own format, so we take the raw
     * values with chesslib's own tag parser instead.
     */
    private GameMeta readMeta(String pgn) {
        var tags = readTags(pgn);

        return new GameMeta(
                tags.get("White"),
                tags.get("Black"),
                tags.get("Result"),
                playedAt(tags),
                tags.get("ECO"),
                tags.get("TimeControl"));
    }

    /**
     * The position the game starts from: the FEN tag when the PGN has one,
     * otherwise the standard starting position. Reads only the header.
     */
    public String startFen(String pgn) {
        var fen = readTags(pgn).get("FEN");
        return fen != null ? fen : STANDARD_START_FEN;
    }

    private static Map<String, String> readTags(String pgn) {
        var tags = new HashMap<String, String>();
        for (var line : pgn.lines().map(String::strip).toList()) {
            if (line.isEmpty()) {
                continue;
            }
            if (!PgnProperty.isProperty(line)) {
                break; // header is over, move text starts
            }
            var tag = PgnProperty.parsePgnProperty(line);
            if (tag != null && tag.value != null && !tag.value.isBlank()) {
                tags.put(tag.name, tag.value);
            }
        }
        return tags;
    }

    private static Instant playedAt(Map<String, String> tags) {
        var utcDate = tags.get("UTCDate");
        var utcTime = tags.get("UTCTime");
        if (utcDate != null && utcTime != null) {
            try {
                var date = LocalDate.parse(utcDate, PGN_DATE);
                var time = LocalTime.parse(utcTime, PGN_TIME);
                return LocalDateTime.of(date, time).toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // fall through to Date
            }
        }

        var date = tags.get("Date");
        if (date != null) {
            try {
                return LocalDate.parse(date, PGN_DATE).atStartOfDay().toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // e.g. "????.??.??", unknown date
            }
        }

        return null;
    }

    private Game readSingleGame(String pgn) {
        try {
            var temp = Files.createTempFile("quarry-", ".pgn");
            try {
                Files.writeString(temp, pgn);
                var holder = new PgnHolder(temp.toString());
                holder.loadPgn();
                if (holder.getGames().isEmpty()) {
                    throw new IllegalArgumentException("PGN contained no game");
                }
                var game = holder.getGames().getFirst();
                game.loadMoveText();
                return game;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read PGN", e);
        } catch (Exception e) {
            throw new IllegalStateException("Could not parse PGN", e);
        }
    }

    public record ParsedGame(GameMeta meta, List<ParsedMove> moves) {
    }

    /** Header metadata of one game. Any tag missing from the PGN is null. */
    public record GameMeta(String white, String black, String result, Instant playedAt, String eco,
                           String timeControl) {
    }

    public record ParsedMove(int ply, String fen, String san, String uci) {
    }
}
