package ch.iselaj.quarry.position;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PositionService {

    private static final Logger log = LoggerFactory.getLogger(PositionService.class);

    private final PositionRepository repository;

    public PositionService(PositionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public int extract(Long gameId, List<PgnParser.ParsedMove> moves) {
        if (repository.existsByGameId(gameId)) {
            return 0;
        }

        var positions = moves.stream()
                .map(m -> new Position(gameId, m.ply(), m.fen(), m.san(), m.uci()))
                .toList();

        repository.saveAll(positions);
        return positions.size();
    }

    /** The stored moves of one game in ply order, empty if the game has none. */
    @Transactional(readOnly = true)
    public List<PgnParser.ParsedMove> movesOf(Long gameId) {
        return repository.findByGameIdOrderByPly(gameId).stream()
                .map(p -> new PgnParser.ParsedMove(p.getPly(), p.getFen(), p.getSan(), p.getUci()))
                .toList();
    }
}
