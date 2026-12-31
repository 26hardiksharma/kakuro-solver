package com.kakuro.engine;

import java.util.*;

public class KakuroGenerator {
    public enum Difficulty {
        EASY(5, 5, 0.34, 4, 30),
        MEDIUM(7, 7, 0.28, 6, 20),
        HARD(9, 9, 0.27, 7, 10);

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
            boolean symmetric = attempt < (difficulty.maxUniqueAttempts * 2) / 3;
            boolean[][] black = generateScatteredLayout(rows, cols, difficulty.blackDensity, maxRun, symmetric);
            if (black == null) continue;

            int[][] values = new int[rows][cols];
            if (!fillValues(black, values, rows, cols)) continue;

            Board board = buildBoardWithClues(black, values, rows, cols);
            if (fallback == null) {
                fallback = board;
            }

            if (rows * cols <= 81) {
                Solver solver = new Solver(board);
                int solutions = solver.countSolutions(2);
                if (solutions == 1) {
                    return new GeneratedPuzzle(board, true);
                }
            } else {
                // Ensure larger boards (10x10-12x12) are solvable well within the API attempt limit
                Solver solver = new Solver(board);
                if (solver.solveMRV(150_000L)) {
                    for (int r = 0; r < rows; r++) {
                        for (int c = 0; c < cols; c++) {
                            if (!board.getCell(r, c).isBlack) board.getCell(r, c).value = 0;
                        }
                    }
                    return new GeneratedPuzzle(board, false);
                }
            }
        }

        if (fallback != null) {
            return new GeneratedPuzzle(fallback, false);
        }

        // Last resort: non-symmetric scattered layout with relaxed maxRun
        for (int attempt = 0; attempt < 20; attempt++) {
            boolean[][] black = generateScatteredLayout(rows, cols, 0.25, CombinationGenerator.MAX_LENGTH, false);
            if (black == null) continue;
            int[][] values = new int[rows][cols];
            if (fillValues(black, values, rows, cols)) {
                Board board = buildBoardWithClues(black, values, rows, cols);
                boolean unique = rows * cols <= 64 && new Solver(board).countSolutions(2) == 1;
                return new GeneratedPuzzle(board, unique);
            }
        }

        throw new IllegalStateException("Failed to generate a valid Kakuro layout.");
    }

    /**
     * Builds an organic, scattered black-cell pattern by starting from an open interior,
     * splitting any overly long runs, and placing random black cells (optionally symmetric)
     * only when doing so keeps every run in [2, maxRun], keeps all white cells connected,
     * and avoids solid all-black interior rows/columns.
     */
    private boolean[][] generateScatteredLayout(
            int rows,
            int cols,
            double targetDensity,
            int maxRun,
            boolean symmetric) {
        int innerCells = (rows - 1) * (cols - 1);
        int targetBlack = Math.max(1, (int) Math.round(innerCells * targetDensity));

        for (int tries = 0; tries < 80; tries++) {
            boolean[][] black = new boolean[rows][cols];
            for (int r = 0; r < rows; r++) black[r][0] = true;
            for (int c = 0; c < cols; c++) black[0][c] = true;

            int placed = 0;

            // Phase 1: Randomly scatter black cells without creating 1-cell runs or disconnecting the grid.
            List<int[]> candidates = new ArrayList<>(innerCells);
            for (int r = 1; r < rows; r++) {
                for (int c = 1; c < cols; c++) {
                    candidates.add(new int[]{r, c});
                }
            }
            Collections.shuffle(candidates, random);

            for (int[] pos : candidates) {
                if (placed >= targetBlack) break;
                int r = pos[0];
                int c = pos[1];
                if (black[r][c]) continue;

                int sr = rows - r;
                int sc = cols - c;
                boolean hasTwin = symmetric && (sr != r || sc != c)
                        && sr >= 1 && sr < rows && sc >= 1 && sc < cols;

                black[r][c] = true;
                if (hasTwin) black[sr][sc] = true;

                if (hasNoSingleCellRuns(black, rows, cols)
                        && hasNoSolidInteriorLines(black, rows, cols)
                        && isConnected(black, rows, cols)) {
                    placed += hasTwin ? 2 : 1;
                } else {
                    black[r][c] = false;
                    if (hasTwin) black[sr][sc] = false;
                }
            }

            // Phase 2: Break up any run still longer than maxRun at a random interior offset.
            if (!splitLongRuns(black, rows, cols, maxRun, symmetric)) {
                continue;
            }

            if (isValidLayout(black, rows, cols, maxRun, Math.max(4, innerCells / 2))) {
                return black;
            }
        }

        return null;
    }

    private boolean splitLongRuns(
            boolean[][] black,
            int rows,
            int cols,
            int maxRun,
            boolean symmetric) {
        for (int guard = 0; guard < 120; guard++) {
            int[] splitRun = findLongRun(black, rows, cols, maxRun);
            if (splitRun == null) return true;

            boolean horizontal = splitRun[0] == 0;
            int fixed = splitRun[1];
            int start = splitRun[2];
            int len = splitRun[3];

            // Valid split positions keep at least 2 white cells on each side
            int lo = start + 2;
            int hi = start + len - 3;
            if (lo > hi) return false;

            List<Integer> positions = new ArrayList<>();
            for (int p = lo; p <= hi; p++) positions.add(p);
            Collections.shuffle(positions, random);

            boolean placed = false;
            for (int p : positions) {
                int r = horizontal ? fixed : p;
                int c = horizontal ? p : fixed;
                int sr = rows - r;
                int sc = cols - c;
                boolean hasTwin = symmetric && (sr != r || sc != c)
                        && sr >= 1 && sr < rows && sc >= 1 && sc < cols;

                boolean wasR = black[r][c];
                boolean wasS = hasTwin && black[sr][sc];
                black[r][c] = true;
                if (hasTwin) black[sr][sc] = true;

                if (hasNoSingleCellRuns(black, rows, cols)
                        && hasNoSolidInteriorLines(black, rows, cols)
                        && isConnected(black, rows, cols)) {
                    placed = true;
                    break;
                }

                // If symmetric twin failed, try placing just the single cell to break the run
                black[r][c] = wasR;
                if (hasTwin) black[sr][sc] = wasS;
                black[r][c] = true;
                if (hasNoSingleCellRuns(black, rows, cols)
                        && hasNoSolidInteriorLines(black, rows, cols)
                        && isConnected(black, rows, cols)) {
                    placed = true;
                    break;
                }
                black[r][c] = wasR;
            }

            if (!placed) return false;
        }
        return false;
    }

    /** Returns {0=horizontal|1=vertical, rowOrCol, start, length} of the first run exceeding maxRun, or null. */
    private int[] findLongRun(boolean[][] black, int rows, int cols, int maxRun) {
        for (int r = 1; r < rows; r++) {
            int c = 1;
            while (c < cols) {
                if (black[r][c]) {
                    c++;
                    continue;
                }
                int start = c;
                while (c < cols && !black[r][c]) c++;
                if (c - start > maxRun) {
                    return new int[]{0, r, start, c - start};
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
                int start = r;
                while (r < rows && !black[r][c]) r++;
                if (r - start > maxRun) {
                    return new int[]{1, c, start, r - start};
                }
            }
        }
        return null;
    }

    private boolean hasNoSingleCellRuns(boolean[][] black, int rows, int cols) {
        for (int r = 1; r < rows; r++) {
            int c = 1;
            while (c < cols) {
                if (black[r][c]) {
                    c++;
                    continue;
                }
                int start = c;
                while (c < cols && !black[r][c]) c++;
                if (c - start < 2) return false;
            }
        }
        for (int c = 1; c < cols; c++) {
            int r = 1;
            while (r < rows) {
                if (black[r][c]) {
                    r++;
                    continue;
                }
                int start = r;
                while (r < rows && !black[r][c]) r++;
                if (r - start < 2) return false;
            }
        }
        return true;
    }

    private boolean hasNoSolidInteriorLines(boolean[][] black, int rows, int cols) {
        for (int r = 1; r < rows; r++) {
            boolean allBlack = true;
            for (int c = 1; c < cols; c++) {
                if (!black[r][c]) {
                    allBlack = false;
                    break;
                }
            }
            if (allBlack) return false;
        }
        for (int c = 1; c < cols; c++) {
            boolean allBlack = true;
            for (int r = 1; r < rows; r++) {
                if (!black[r][c]) {
                    allBlack = false;
                    break;
                }
            }
            if (allBlack) return false;
        }
        return true;
    }

    private boolean isConnected(boolean[][] black, int rows, int cols) {
        int whiteCount = 0;
        int startR = -1;
        int startC = -1;
        for (int r = 1; r < rows; r++) {
            for (int c = 1; c < cols; c++) {
                if (!black[r][c]) {
                    if (startR == -1) {
                        startR = r;
                        startC = c;
                    }
                    whiteCount++;
                }
            }
        }
        if (whiteCount == 0) return false;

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

    private boolean isValidLayout(
            boolean[][] black,
            int rows,
            int cols,
            int maxRun,
            int minWhiteCells) {
        int whiteCount = 0;
        for (int r = 1; r < rows; r++) {
            for (int c = 1; c < cols; c++) {
                if (!black[r][c]) whiteCount++;
            }
        }
        if (whiteCount < minWhiteCells) return false;
        return findLongRun(black, rows, cols, maxRun) == null
                && hasNoSingleCellRuns(black, rows, cols)
                && hasNoSolidInteriorLines(black, rows, cols)
                && isConnected(black, rows, cols);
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
