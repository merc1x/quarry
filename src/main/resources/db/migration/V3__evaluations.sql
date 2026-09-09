CREATE TABLE evaluations (
    id             BIGSERIAL PRIMARY KEY,
    fen            TEXT        NOT NULL,
    depth          INT         NOT NULL,
    centipawns     INT,
    mate_in        INT,
    best_move      VARCHAR(6)  NOT NULL,
    engine_version VARCHAR(50) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT ck_evaluations_score CHECK (centipawns IS NOT NULL OR mate_in IS NOT NULL)
);

-- One evaluation per position and depth. This is what makes the cache work,
-- since opening positions repeat across hundreds of games.
CREATE UNIQUE INDEX ux_evaluations_fen_depth ON evaluations (fen, depth);