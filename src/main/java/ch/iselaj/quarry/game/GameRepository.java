package ch.iselaj.quarry.game;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GameRepository extends JpaRepository<Game, Long> {

    boolean existsBySourceAndExternalId(String source, String externalId);

    /**
     * All games of one source where the player had either colour, ignoring
     * case, newest first. Selects straight into the response record, so the
     * PGN is never loaded and the ply count comes from the same query
     * instead of one extra query per game.
     */
    @Query("""
            select new ch.iselaj.quarry.game.GameSummaryResponse(
                g.id, g.source, g.externalId, g.playedAt, g.white, g.black,
                g.result, g.eco, g.timeControl,
                (select count(p) from Position p where p.gameId = g.id))
            from Game g
            where g.source = :source
              and (lower(g.white) = lower(:username) or lower(g.black) = lower(:username))
            order by g.playedAt desc nulls last, g.id desc
            """)
    List<GameSummaryResponse> findByPlayer(String source, String username);
}
