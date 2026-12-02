package ch.iselaj.quarry.evaluation;

import ch.iselaj.quarry.game.GameQueryService;
import ch.iselaj.quarry.position.PgnParser;
import ch.iselaj.quarry.position.PgnParser.ParsedMove;
import ch.iselaj.quarry.position.PositionService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lines up the stored evaluations with the moves of one game. This is
 * arithmetic on what the engine said, it does not judge the moves.
 */
@Service
public class AnalysisService {

    /** Every score is clamped to this, mate included, so one forced mate does not swamp the game. */
    static final int CAP = 1000;

    private final GameQueryService games;
    private final PositionService positions;
    private final PgnParser parser;
    private final EvaluationService evaluations;
    private final EvaluationRepository repository;

    public AnalysisService(GameQueryService games, PositionService positions, PgnParser parser,
                           EvaluationService evaluations, EvaluationRepository repository) {
        this.games = games;
        this.positions = positions;
        this.parser = parser;
        this.evaluations = evaluations;
        this.repository = repository;
    }

    /** May run the engine for positions that are not cached yet, so the first call can be slow. */
    public AnalysisResponse analyse(Long gameId, int depth) {
        var startFen = parser.startFen(games.pgn(gameId));
        var moves = positions.movesOf(gameId);

        var fens = new ArrayList<String>(moves.size() + 1);
        fens.add(startFen);
        moves.forEach(m -> fens.add(m.fen()));
        var distinct = fens.stream().distinct().toList();

        int pending = (int) (distinct.size() - repository.countByDepthAndFenIn(depth, distinct));

        var byFen = evaluations.evaluateAll(distinct, depth).stream()
                .collect(Collectors.toMap(Evaluation::getFen, Function.identity()));

        return new AnalysisResponse(gameId, depth, pending, analyseMoves(startFen, moves, byFen));
    }

    static List<AnalysisResponse.Move> analyseMoves(String startFen, List<ParsedMove> moves,
                                                    Map<String, Evaluation> byFen) {
        var result = new ArrayList<AnalysisResponse.Move>(moves.size());
        var fenBefore = startFen;

        for (var move : moves) {
            var before = byFen.get(fenBefore);
            var after = byFen.get(move.fen());
            var white = whiteToMove(fenBefore);

            int evalBefore = score(before);
            int evalAfter = score(after);
            int loss = Math.max(0, white ? evalBefore - evalAfter : evalAfter - evalBefore);

            result.add(new AnalysisResponse.Move(move.ply(), move.san(), move.uci(), white ? "white" : "black",
                    evalBefore, evalAfter, loss, before.getBestMove()));
            fenBefore = move.fen();
        }
        return result;
    }

    /** White's point of view, clamped to +/-CAP. */
    static int score(Evaluation e) {
        var mate = e.getMateIn();
        if (mate != null) {
            if (mate != 0) {
                return mate > 0 ? CAP : -CAP;
            }
            // "mate 0": the side to move is already checkmated
            return whiteToMove(e.getFen()) ? -CAP : CAP;
        }
        return Math.clamp(e.getCentipawns(), -CAP, CAP);
    }

    private static boolean whiteToMove(String fen) {
        var parts = fen.split("\\s+");
        return parts.length < 2 || parts[1].equals("w");
    }
}
