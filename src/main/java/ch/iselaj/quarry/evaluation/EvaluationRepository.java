package ch.iselaj.quarry.evaluation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    Optional<Evaluation> findByFenAndDepth(String fen, int depth);

    /** How many of these positions are already cached at this depth. */
    long countByDepthAndFenIn(int depth, Collection<String> fens);
}
