package ch.iselaj.quarry.game;

import java.time.Instant;

/** One entry in a player's game list. No PGN, it is large and a list does not need it. */
public record GameSummaryResponse(Long id, String source, String externalId, Instant playedAt,
                                  String white, String black, String result, String eco,
                                  String timeControl, long plies) {
}
