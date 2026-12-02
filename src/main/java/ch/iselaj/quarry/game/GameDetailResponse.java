package ch.iselaj.quarry.game;

import java.time.Instant;
import java.util.List;

public record GameDetailResponse(Long id, String source, String externalId, Instant playedAt,
                                 String white, String black, String result, String eco,
                                 String timeControl, String pgn, List<Move> moves) {

    public record Move(int ply, String san, String uci, String fen) {
    }
}
