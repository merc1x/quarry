package ch.iselaj.quarry.evaluation;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "evaluations")
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String fen;

    @Column(nullable = false)
    private int depth;

    private Integer centipawns;

    @Column(name = "mate_in")
    private Integer mateIn;

    @Column(name = "best_move", nullable = false)
    private String bestMove;

    @Column(name = "engine_version", nullable = false)
    private String engineVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Evaluation() {
    }

    public Evaluation(String fen, int depth, Integer centipawns, Integer mateIn,
                      String bestMove, String engineVersion) {
        this.fen = fen;
        this.depth = depth;
        this.centipawns = centipawns;
        this.mateIn = mateIn;
        this.bestMove = bestMove;
        this.engineVersion = engineVersion;
    }

    public Long getId() {
        return id;
    }

    public String getFen() {
        return fen;
    }

    public int getDepth() {
        return depth;
    }

    public Integer getCentipawns() {
        return centipawns;
    }

    public Integer getMateIn() {
        return mateIn;
    }

    public String getBestMove() {
        return bestMove;
    }

    public String getEngineVersion() {
        return engineVersion;
    }
}
