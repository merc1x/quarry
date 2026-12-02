package ch.iselaj.quarry.position;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PositionRepository extends JpaRepository<Position, Long> {

    boolean existsByGameId(Long gameId);

    List<Position> findByGameIdOrderByPly(Long gameId);
}