package ch.iselaj.quarry.source;

import java.util.List;
import java.util.stream.Stream;

public class FakeGameSource implements GameSource {

    /** A normal Lichess export with every tag the import reads. */
    public static final String FULL_PGN = """
            [Event "Rated Blitz game"]
            [Site "https://lichess.org/abcd1234"]
            [Date "2024.03.05"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]
            [UTCDate "2024.03.05"]
            [UTCTime "18:42:07"]
            [ECO "C60"]
            [TimeControl "180+2"]

            1. e4 e5 2. Nf3 Nc6 3. Bb5 1-0
            """;

    /** No ECO, no UTC tags, so played_at has to fall back to Date. */
    public static final String SPARSE_PGN = """
            [Event "Casual game"]
            [Date "2023.11.20"]
            [White "Bob"]
            [Black "Carol"]
            [Result "0-1"]
            [TimeControl "600+0"]

            1. d4 d5 2. c4 e6 3. Nc3 0-1
            """;

    @Override
    public String name() {
        return "fake";
    }

    @Override
    public Stream<RawGame> fetchGames(String username, int max) {
        return List.of(
                new RawGame("game-1", FULL_PGN),
                new RawGame("game-2", SPARSE_PGN)
        ).stream();
    }
}
