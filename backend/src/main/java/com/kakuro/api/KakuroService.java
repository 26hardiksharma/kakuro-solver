package com.kakuro.api;

import com.kakuro.api.dto.*;
import com.kakuro.engine.Board;
import com.kakuro.engine.Cell;
import com.kakuro.engine.CombinationGenerator;
import com.kakuro.engine.Solver;
import org.springframework.stereotype.Service;

@Service
public class KakuroService {
    private static final int MAX_GRID_SIZE = 20;
    private static final long DEFAULT_MAX_ATTEMPTS = 500_000L;
    private static final long HARD_MAX_ATTEMPTS = 2_000_000L;

    public KakuroService() {
        CombinationGenerator.initialize();
    }

    public SolveResponse solve(SolveRequest request) {
        Board board = buildBoard(request);
        long maxAttempts = resolveMaxAttempts(request.maxAttempts());
        Solver solver = new Solver(board);

        long start = System.nanoTime();
        boolean solved = solver.solveMRV(maxAttempts);
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;

        if (solved) {
            return new SolveResponse(true, false, board.toValueGrid(), solver.getAttempts(), elapsedMs, null);
        }

        if (solver.wasAborted()) {
            return new SolveResponse(
                    false,
                    true,
                    null,
                    solver.getAttempts(),
                    elapsedMs,
                    "Search exceeded attempt limit (" + maxAttempts + ").");
        }

        return new SolveResponse(false, false, null, solver.getAttempts(), elapsedMs, "No solution exists.");
    }

    public UniqueCheckResponse checkUnique(SolveRequest request) {
        Board board = buildBoard(request);
        Solver solver = new Solver(board);

        long start = System.nanoTime();
        int count = solver.countSolutions(2);
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;

        return new UniqueCheckResponse(count, count == 1, solver.getAttempts(), elapsedMs);
    }

    private Board buildBoard(SolveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        if (request.rows() < 2 || request.cols() < 2
                || request.rows() > MAX_GRID_SIZE || request.cols() > MAX_GRID_SIZE) {
            throw new IllegalArgumentException(
                    "Grid dimensions must be between 2x2 and " + MAX_GRID_SIZE + "x" + MAX_GRID_SIZE + ".");
        }
        if (request.blackCells() == null || request.blackCells().isEmpty()) {
            throw new IllegalArgumentException("At least one black clue cell is required.");
        }

        Board board = new Board(request.rows(), request.cols());

        for (BlackCellInput black : request.blackCells()) {
            if (black.acrossSum() < 0 || black.downSum() < 0) {
                throw new IllegalArgumentException(
                        "Clue sums cannot be negative at (" + black.row() + ", " + black.col() + ").");
            }
            board.setBlackCell(black.row(), black.col(), black.acrossSum(), black.downSum());
        }

        if (request.prefilled() != null) {
            for (PrefilledCellInput pre : request.prefilled()) {
                Cell cell = board.getCell(pre.row(), pre.col());
                if (cell.isBlack) {
                    throw new IllegalArgumentException(
                            "Cannot prefill black cell at (" + pre.row() + ", " + pre.col() + ").");
                }
                if (pre.value() < 1 || pre.value() > CombinationGenerator.MAX_DIGIT) {
                    throw new IllegalArgumentException(
                            "Prefilled value must be between 1 and 9 at (" + pre.row() + ", " + pre.col() + ").");
                }
                cell.value = pre.value();
            }
        }

        board.initializeRuns();
        return board;
    }

    private long resolveMaxAttempts(Long requested) {
        if (requested == null || requested <= 0) {
            return DEFAULT_MAX_ATTEMPTS;
        }
        return Math.min(requested, HARD_MAX_ATTEMPTS);
    }
}
