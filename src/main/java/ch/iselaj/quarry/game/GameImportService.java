package ch.iselaj.quarry.game;

import ch.iselaj.quarry.position.PgnParser;
import ch.iselaj.quarry.position.PositionService;
import ch.iselaj.quarry.source.GameSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import ch.iselaj.quarry.position.PositionService;

@Service
public class GameImportService {

    private static final Logger log = LoggerFactory.getLogger(GameImportService.class);

    private final Map<String, GameSource> sources;
    private final GameRepository repository;
    private final PgnParser parser;
    private final PositionService positions;

    public GameImportService(List<GameSource> sources, GameRepository repository, PgnParser parser,
                             PositionService positions) {
        this.sources = sources.stream()
                .collect(Collectors.toUnmodifiableMap(GameSource::name, Function.identity()));
        this.repository = repository;
        this.parser = parser;
        this.positions = positions;
    }

    public ImportResult importGames(String sourceName, String username, int max) {
        var source = sources.get(sourceName);
        if (source == null) {
            throw new UnknownSourceException(sourceName, sources.keySet());
        }

        int imported = 0;
        int skipped = 0;

        try (var games = source.fetchGames(username, max)) {
            for (var raw : (Iterable<ch.iselaj.quarry.source.RawGame>) games::iterator) {
                if (repository.existsBySourceAndExternalId(source.name(), raw.externalId())) {
                    skipped++;
                    continue;
                }
                var parsed = parser.parse(raw.payload());
                var meta = parsed.meta();

                var game = new Game(source.name(), raw.externalId(), raw.payload());
                game.setWhite(meta.white());
                game.setBlack(meta.black());
                game.setResult(meta.result());
                game.setPlayedAt(meta.playedAt());
                game.setEco(meta.eco());
                game.setTimeControl(meta.timeControl());
                game = repository.save(game);

                positions.extract(game.getId(), parsed.moves());
                imported++;
            }
        }

        log.info("import finished for {}, imported {}, skipped {}", username, imported, skipped);
        return new ImportResult(imported, skipped);
    }

    public record ImportResult(int imported, int skipped) {
    }
}