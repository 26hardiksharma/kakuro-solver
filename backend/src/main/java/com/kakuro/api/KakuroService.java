package com.kakuro.api;

import com.kakuro.api.dto.*;
import com.kakuro.engine.Board;
import com.kakuro.engine.Cell;
import com.kakuro.engine.CombinationGenerator;
import com.kakuro.engine.KakuroGenerator;
import com.kakuro.engine.Solver;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class KakuroService {
    private static final int MAX_GRID_SIZE = 20;
    private static final long DEFAULT_MAX_ATTEMPTS = 1_000_000L;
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

    public GenerateResponse generate(GenerateRequest request) {
        KakuroGenerator.Difficulty difficulty = parseDifficulty(request == null ? null : request.difficulty());
        int rows = (request == null || request.rows() == null) ? difficulty.defaultSize : request.rows();
        int cols = (request == null || request.cols() == null) ? difficulty.defaultSize : request.cols();

        long start = System.nanoTime();
        KakuroGenerator.GeneratedPuzzle generated = new KakuroGenerator().generate(rows, cols, difficulty);
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;

        Board board = generated.board();
        List<BlackCellInput> blackCells = new ArrayList<>();
        for (int r = 0; r < board.getRows(); r++) {
            for (int c = 0; c < board.getCols(); c++) {
                Cell cell = board.getCell(r, c);
                if (cell.isBlack) {
                    blackCells.add(new BlackCellInput(r, c, cell.acrossSum, cell.downSum));
                }
            }
        }

        return new GenerateResponse(
                board.getRows(),
                board.getCols(),
                difficulty.name().toLowerCase(Locale.ROOT),
                generated.unique(),
                blackCells,
                elapsedMs);
    }

    private KakuroGenerator.Difficulty parseDifficulty(String raw) {
        if (raw == null || raw.isBlank()) {
            return KakuroGenerator.Difficulty.MEDIUM;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "easy" -> KakuroGenerator.Difficulty.EASY;
            case "medium" -> KakuroGenerator.Difficulty.MEDIUM;
            case "hard" -> KakuroGenerator.Difficulty.HARD;
            default -> throw new IllegalArgumentException(
                    "Invalid difficulty '" + raw + "'. Use easy, medium, or hard.");
        };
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
