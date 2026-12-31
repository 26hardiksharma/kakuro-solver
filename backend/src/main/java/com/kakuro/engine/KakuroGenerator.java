package com.kakuro.engine;

import java.util.*;

public class KakuroGenerator {
    public enum Difficulty {
        EASY(5, 5, 0.36, 4, 40),
        MEDIUM(7, 7, 0.27, 6, 30),
        HARD(9, 9, 0.20, 8, 12);

        public final int defaultSize;
        public final int minSize;
        final double blackDensity;
        final int maxRunLength;
        final int maxUniqueAttempts;

        Difficulty(int defaultSize, int minSize, double blackDensity, int maxRunLength, int maxUniqueAttempts) {
            this.defaultSize = defaultSize;
            this.minSize = minSize;
            this.blackDensity = blackDensity;
            this.maxRunLength = maxRunLength;
            this.maxUniqueAttempts = maxUniqueAttempts;
        }
    }

    public record GeneratedPuzzle(Board board, boolean unique) {
    }

    private final Random random;

    public KakuroGenerator() {
        this(new Random());
    }

    public KakuroGenerator(Random random) {
        this.random = random;
    }

    public GeneratedPuzzle generate(int rows, int cols, Difficulty difficulty) {
        if (rows < 4 || cols < 4 || rows > 12 || cols > 12) {
            throw new IllegalArgumentException("Generator dimensions must be between 4x4 and 12x12.");
        }
        CombinationGenerator.initialize();

        Board fallback = null;
        int maxRun = Math.min(difficulty.maxRunLength, CombinationGenerator.MAX_LENGTH);

        for (int attempt = 0; attempt < difficulty.maxUniqueAttempts; attempt++) {
            boolean[][] black = generateValidLayout(rows, cols, difficulty.blackDensity, maxRun, attempt < 25);
            if (black == null) continue;

            int[][] values = new int[rows][cols];
            if (!fillValues(black, values, rows, cols)) continue;

            Board board = buildBoardWithClues(black, values, rows, cols);
            if (fallback == null) {
                fallback = board;
            }

            // Only run uniqueness check on small/medium boards or early attempts to keep latency snappy
            if (rows * cols <= 81) {
                Solver solver = new Solver(board);
                int solutions = solver.countSolutions(2);
                if (solutions == 1) {
                    return new GeneratedPuzzle(board, true);
                }
            } else if (fallback != null) {
                return new GeneratedPuzzle(fallback, false);
            }
        }

        if (fallback != null) {
            return new GeneratedPuzzle(fallback, false);
        }

        // Guaranteed deterministic fallback layout (4+ safe alternating blocks)
        boolean[][] safeBlack = buildSafeFallbackLayout(rows, cols, maxRun);
        int[][] values = new int[rows][cols];
        if (!fillValues(safeBlack, values, rows, cols)) {
            throw new IllegalStateException("Failed to fill generated Kakuro board.");
        }
        Board board = buildBoardWithClues(safeBlack, values, rows, cols);
        boolean unique = rows * cols <= 64 && new Solver(board).countSolutions(2) == 1;
        return new GeneratedPuzzle(board, unique);
    }

    private boolean[][] generateValidLayout(
            int rows,
            int cols,
            double density,
            int maxRun,
            boolean symmetric) {
        int innerRows = rows - 1;
        int innerCols = cols - 1;

        for (int tries = 0; tries < 250; tries++) {
            boolean[][] black = new boolean[rows][cols];
            for (int r = 0; r < rows; r++) black[r][0] = true;
            for (int c = 0; c < cols; c++) black[0][c] = true;

            for (int r = 1; r < rows; r++) {
                for (int c = 1; c < cols; c++) {
                    if (symmetric) {
                        int sr = rows - r;
                        int sc = cols - c;
                        if (r > sr || (r == sr && c > sc)) continue;
                        if (random.nextDouble() < density) {
                            black[r][c] = true;
                            if (sr >= 1 && sr < rows && sc >= 1 && sc < cols) {
                                black[sr][sc] = true;
                            }
                        }
                    } else if (random.nextDouble() < density) {
                        black[r][c] = true;
                    }
                }
            }

            if (isValidLayout(black, rows, cols, maxRun, (innerRows * innerCols) / 3)) {
                return black;
            }
        }
        return null;
    }

    private boolean[][] buildSafeFallbackLayout(int rows, int cols, int maxRun) {
        boolean[][] black = new boolean[rows][cols];
        for (int r = 0; r < rows; r++) black[r][0] = true;
        for (int c = 0; c < cols; c++) black[0][c] = true;

        // Place periodic divider walls so every run stays within [2, maxRun]
        int step = Math.max(3, Math.min(maxRun, 4));
        for (int r = step; r < rows - 2; r += step) {
            for (int c = 1; c < cols; c++) {
                black[r][c] = true;
            }
        }
        for (int c = step; c < cols - 2; c += step) {
            for (int r = 1; r < rows; r++) {
                black[r][c] = true;
            }
        }
        return black;
    }

    private boolean isValidLayout(
            boolean[][] black,
            int rows,
            int cols,
            int maxRun,
            int minWhiteCells) {
        int whiteCount = 0;
        int startR = -1;
        int startC = -1;

        for (int r = 1; r < rows; r++) {
            int c = 1;
            while (c < cols) {
                if (black[r][c]) {
                    c++;
                    continue;
                }
                int len = 0;
                while (c < cols && !black[r][c]) {
                    if (startR == -1) {
                        startR = r;
                        startC = c;
                    }
                    whiteCount++;
                    len++;
                    c++;
                }
                if (len < 2 || len > maxRun) return false;
            }
        }

        if (whiteCount < Math.max(4, minWhiteCells)) return false;

        for (int c = 1; c < cols; c++) {
            int r = 1;
            while (r < rows) {
                if (black[r][c]) {
                    r++;
                    continue;
                }
                int len = 0;
                while (r < rows && !black[r][c]) {
                    len++;
                    r++;
                }
                if (len < 2 || len > maxRun) return false;
            }
        }

        // Check white cells form a single connected component
        boolean[][] visited = new boolean[rows][cols];
        ArrayDeque<int[]> bfs = new ArrayDeque<>();
        visited[startR][startC] = true;
        bfs.addLast(new int[]{startR, startC});
        int seen = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        while (!bfs.isEmpty()) {
            int[] cur = bfs.pollFirst();
            seen++;
            for (int[] d : dirs) {
                int nr = cur[0] + d[0];
                int nc = cur[1] + d[1];
                if (nr >= 1 && nr < rows && nc >= 1 && nc < cols
                        && !black[nr][nc] && !visited[nr][nc]) {
                    visited[nr][nc] = true;
                    bfs.addLast(new int[]{nr, nc});
                }
            }
        }

        return seen == whiteCount;
    }

    private boolean fillValues(boolean[][] black, int[][] values, int rows, int cols) {
        int[][] hRunId = new int[rows][cols];
        int[][] vRunId = new int[rows][cols];
        int hCount = 0;
        int vCount = 0;
        List<int[]> white = new ArrayList<>();

        for (int r = 1; r < rows; r++) {
            int c = 1;
            while (c < cols) {
                if (black[r][c]) {
                    c++;
                    continue;
                }
                int id = hCount++;
                while (c < cols && !black[r][c]) {
                    hRunId[r][c] = id;
                    white.add(new int[]{r, c});
                    c++;
                }
            }
        }

        for (int c = 1; c < cols; c++) {
            int r = 1;
            while (r < rows) {
                if (black[r][c]) {
                    r++;
                    continue;
                }
                int id = vCount++;
                while (r < rows && !black[r][c]) {
                    vRunId[r][c] = id;
                    r++;
                }
            }
        }

        int[] hUsed = new int[hCount];
        int[] vUsed = new int[vCount];
        int[] steps = {0};
        return fillStep(white, values, hRunId, vRunId, hUsed, vUsed, steps);
    }

    private boolean fillStep(
            List<int[]> white,
            int[][] values,
            int[][] hRunId,
            int[][] vRunId,
            int[] hUsed,
            int[] vUsed,
            int[] steps) {
        if (++steps[0] > 5000) return false;

        int[] best = null;
        int bestMask = 0;
        int bestCount = Integer.MAX_VALUE;

        for (int[] cell : white) {
            int r = cell[0];
            int c = cell[1];
            if (values[r][c] != 0) continue;

            int avail = Cell.ALL_DIGITS_MASK & ~(hUsed[hRunId[r][c]] | vUsed[vRunId[r][c]]);
            int count = Integer.bitCount(avail);
            if (count == 0) return false;
            if (count < bestCount) {
                bestCount = count;
                bestMask = avail;
                best = cell;
                if (count == 1) break;
            }
        }

        if (best == null) return true;

        int r = best[0];
        int c = best[1];
        int hId = hRunId[r][c];
        int vId = vRunId[r][c];

        int[] digits = new int[bestCount];
        int idx = 0;
        int m = bestMask;
        while (m != 0) {
            int bit = m & -m;
            m ^= bit;
            digits[idx++] = Integer.numberOfTrailingZeros(bit);
        }
        // Fisher-Yates shuffle
        for (int i = digits.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = digits[i];
            digits[i] = digits[j];
            digits[j] = tmp;
        }

        for (int d : digits) {
            int bit = 1 << d;
            values[r][c] = d;
            hUsed[hId] |= bit;
            vUsed[vId] |= bit;
            if (fillStep(white, values, hRunId, vRunId, hUsed, vUsed, steps)) {
                return true;
            }
            hUsed[hId] ^= bit;
            vUsed[vId] ^= bit;
            values[r][c] = 0;
        }

        return false;
    }

    private Board buildBoardWithClues(boolean[][] black, int[][] values, int rows, int cols) {
        Board board = new Board(rows, cols);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!black[r][c]) continue;
                int across = 0;
                int down = 0;
                for (int j = c + 1; j < cols && !black[r][j]; j++) across += values[r][j];
                for (int i = r + 1; i < rows && !black[i][c]; i++) down += values[i][c];
                board.setBlackCell(r, c, across, down);
            }
        }
        board.initializeRuns();
        return board;
    }
}
