import java.util.*;

public class Solver {
    private static final class Trail {
        Cell[] cells = new Cell[256];
        int[] prevValues = new int[256];
        int[] prevMasks = new int[256];
        int size = 0;

        void record(Cell c) {
            if (size == cells.length) {
                int newCap = cells.length * 2;
                cells = Arrays.copyOf(cells, newCap);
                prevValues = Arrays.copyOf(prevValues, newCap);
                prevMasks = Arrays.copyOf(prevMasks, newCap);
            }
            cells[size] = c;
            prevValues[size] = c.value;
            prevMasks[size] = c.candidatesMask;
            size++;
        }

        void undoTo(int checkpoint) {
            while (size > checkpoint) {
                size--;
                Cell c = cells[size];
                c.value = prevValues[size];
                c.candidatesMask = prevMasks[size];
            }
        }
    }

    private final Board board;
    private long attempts = 0;

    public Solver(Board board) {
        this.board = board;
    }

    public boolean solve() {
        attempts = 0;
        return solveSimple();
    }

    private boolean solveSimple() {
        Cell cell = board.getEmptyCell();
        if (cell == null) return true;

        for (int i = 1; i < 10; i++) {
            attempts++;
            cell.value = i;
            if (cell.horizontalRun.isValid() && cell.verticalRun.isValid()) {
                if (solveSimple()) return true;
            }
            cell.value = 0;
        }
        return false;
    }

    /**
     * Solves the board using bitmask domain propagation, sum bounds, naked pairs,
     * hidden/naked singles, connected-component decomposition, and MRV search.
     */
    public boolean solveMRV() {
        attempts = 0;

        List<Cell> whiteList = new ArrayList<>();
        for (int i = 0; i < board.getRows(); i++) {
            for (int j = 0; j < board.getCols(); j++) {
                Cell c = board.getCell(i, j);
                if (c.isBlack) continue;
                if (c.horizontalRun == null || c.verticalRun == null) {
                    throw new IllegalStateException("Board runs must be initialized before solving.");
                }
                if (c.value == 0) {
                    c.candidatesMask = Cell.ALL_DIGITS_MASK;
                } else if (c.value >= 1 && c.value <= 9) {
                    c.candidatesMask = 1 << c.value;
                } else {
                    return false;
                }
                whiteList.add(c);
            }
        }

        Cell[] whiteCells = whiteList.toArray(new Cell[0]);
        ArrayDeque<Run> queue = new ArrayDeque<>();
        Trail trail = new Trail();
        int[] runInfo = new int[6];
        Cell[] emptyBuf = new Cell[9];
        int[] perCellAllowed = new int[9];
        boolean[] dead = new boolean[1024];

        for (Run run : board.getAllRuns()) {
            enqueue(run, queue);
        }

        if (!propagate(queue, trail, runInfo, emptyBuf, perCellAllowed, dead)) {
            trail.undoTo(0);
            return false;
        }

        List<Cell[]> components = buildComponents(whiteCells);
        components.sort(Comparator.comparingInt(a -> a.length));

        for (Cell[] component : components) {
            if (!searchMRV(component, queue, trail, runInfo, emptyBuf, perCellAllowed, dead)) {
                trail.undoTo(0);
                return false;
            }
        }
        return true;
    }

    private boolean searchMRV(
            Cell[] component,
            ArrayDeque<Run> queue,
            Trail trail,
            int[] runInfo,
            Cell[] emptyBuf,
            int[] perCellAllowed,
            boolean[] dead) {
        Cell cell = selectMRVCell(component);
        if (cell == null) return true;
        if (cell.candidatesMask == 0) return false;

        int mask = cell.candidatesMask;
        int checkpoint = trail.size;

        while (mask != 0) {
            int bit = mask & -mask;
            mask ^= bit;

            attempts++;
            trail.record(cell);
            cell.value = Integer.numberOfTrailingZeros(bit);
            cell.candidatesMask = bit;

            enqueue(cell.horizontalRun, queue);
            enqueue(cell.verticalRun, queue);

            if (propagate(queue, trail, runInfo, emptyBuf, perCellAllowed, dead)
                    && searchMRV(component, queue, trail, runInfo, emptyBuf, perCellAllowed, dead)) {
                return true;
            }

            trail.undoTo(checkpoint);
        }

        return false;
    }

    private boolean propagate(
            ArrayDeque<Run> queue,
            Trail trail,
            int[] runInfo,
            Cell[] emptyBuf,
            int[] perCellAllowed,
            boolean[] dead) {
        while (!queue.isEmpty()) {
            Run run = queue.pollFirst();
            run.inQueue = false;

            if (!run.analyzeDomains(runInfo, emptyBuf, perCellAllowed, dead)) {
                clearQueue(queue);
                return false;
            }

            int emptyCount = runInfo[2];
            if (emptyCount == 0) continue;

            int requiredMask = runInfo[1];
            int remTarget = runInfo[3];
            int sumMin = runInfo[4];
            int sumMax = runInfo[5];

            // 1. Apply exact per-cell combination consistency + min/max sum bounds.
            for (int i = 0; i < emptyCount; i++) {
                Cell c = emptyBuf[i];
                int m = c.candidatesMask;
                int minC = Integer.numberOfTrailingZeros(m);
                int maxC = 31 - Integer.numberOfLeadingZeros(m);
                int lo = Math.max(1, remTarget - (sumMax - maxC));
                int hi = Math.min(9, remTarget - (sumMin - minC));
                if (lo > hi) {
                    clearQueue(queue);
                    return false;
                }
                int boundsMask = ((1 << (hi + 1)) - 1) ^ ((1 << lo) - 1);
                int narrowed = m & perCellAllowed[i] & boundsMask;
                if (narrowed == 0) {
                    clearQueue(queue);
                    return false;
                }
                if (narrowed != m) {
                    trail.record(c);
                    c.candidatesMask = narrowed;
                    enqueue(c.horizontalRun, queue);
                    enqueue(c.verticalRun, queue);
                }
            }

            // 2. Naked pairs within the run.
            if (emptyCount >= 3) {
                for (int i = 0; i < emptyCount; i++) {
                    Cell a = emptyBuf[i];
                    if (a.value != 0 || Integer.bitCount(a.candidatesMask) != 2) continue;
                    int pairMask = a.candidatesMask;
                    for (int j = i + 1; j < emptyCount; j++) {
                        Cell b = emptyBuf[j];
                        if (b.value == 0 && b.candidatesMask == pairMask) {
                            int inv = ~pairMask;
                            for (int k = 0; k < emptyCount; k++) {
                                if (k == i || k == j) continue;
                                Cell other = emptyBuf[k];
                                if (other.value == 0 && (other.candidatesMask & pairMask) != 0) {
                                    int narrowed = other.candidatesMask & inv;
                                    if (narrowed == 0) {
                                        clearQueue(queue);
                                        return false;
                                    }
                                    trail.record(other);
                                    other.candidatesMask = narrowed;
                                    enqueue(other.horizontalRun, queue);
                                    enqueue(other.verticalRun, queue);
                                }
                            }
                        }
                    }
                }
            }

            // 3. Hidden singles: required digits that fit only one empty cell in the run.
            int req = requiredMask;
            while (req != 0) {
                int bit = req & -req;
                req ^= bit;

                Cell unique = null;
                int matchCount = 0;
                for (int i = 0; i < emptyCount; i++) {
                    Cell c = emptyBuf[i];
                    if (c.value == 0 && (c.candidatesMask & bit) != 0) {
                        unique = c;
                        matchCount++;
                        if (matchCount > 1) break;
                    }
                }
                if (matchCount == 0) {
                    clearQueue(queue);
                    return false;
                }
                if (matchCount == 1 && unique.candidatesMask != bit) {
                    trail.record(unique);
                    unique.candidatesMask = bit;
                    enqueue(unique.horizontalRun, queue);
                    enqueue(unique.verticalRun, queue);
                }
            }

            // 4. Naked singles: assign empty cells reduced to one candidate bit.
            int assignedInPass = 0;
            for (int i = 0; i < emptyCount; i++) {
                Cell c = emptyBuf[i];
                if (c.value == 0 && Integer.bitCount(c.candidatesMask) == 1) {
                    int bit = c.candidatesMask;
                    if ((assignedInPass & bit) != 0) {
                        clearQueue(queue);
                        return false;
                    }
                    assignedInPass |= bit;
                    trail.record(c);
                    c.value = Integer.numberOfTrailingZeros(bit);
                    enqueue(c.horizontalRun, queue);
                    enqueue(c.verticalRun, queue);
                }
            }
        }
        return true;
    }

    private static List<Cell[]> buildComponents(Cell[] whiteCells) {
        Set<Cell> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Cell[]> components = new ArrayList<>();
        ArrayDeque<Cell> bfs = new ArrayDeque<>();

        for (Cell start : whiteCells) {
            if (!visited.add(start)) continue;
            List<Cell> comp = new ArrayList<>();
            bfs.addLast(start);
            while (!bfs.isEmpty()) {
                Cell cur = bfs.pollFirst();
                comp.add(cur);
                for (Cell neighbor : cur.horizontalRun.getCellArray()) {
                    if (visited.add(neighbor)) bfs.addLast(neighbor);
                }
                for (Cell neighbor : cur.verticalRun.getCellArray()) {
                    if (visited.add(neighbor)) bfs.addLast(neighbor);
                }
            }
            components.add(comp.toArray(new Cell[0]));
        }
        return components;
    }

    private Cell selectMRVCell(Cell[] whiteCells) {
        Cell best = null;
        int minCount = Integer.MAX_VALUE;
        int bestScore = Integer.MAX_VALUE;

        for (Cell c : whiteCells) {
            if (c.value != 0) continue;
            int count = Integer.bitCount(c.candidatesMask);
            if (count == 0) return c;

            int hE = countEmpty(c.horizontalRun);
            int vE = countEmpty(c.verticalRun);
            int hFilled = c.horizontalRun.getCellArray().length - hE;
            int vFilled = c.verticalRun.getCellArray().length - vE;
            int score = (hFilled + vFilled > 0 ? 0 : 1000)
                    + Math.min(hE, vE) * 16
                    + Math.max(hE, vE);

            if (count < minCount || (count == minCount && score < bestScore)) {
                minCount = count;
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private static int countEmpty(Run run) {
        int count = 0;
        for (Cell cell : run.getCellArray()) {
            if (cell.value == 0) count++;
        }
        return count;
    }

    private static void enqueue(Run run, ArrayDeque<Run> queue) {
        if (run != null && !run.inQueue) {
            run.inQueue = true;
            queue.addLast(run);
        }
    }

    private static void clearQueue(ArrayDeque<Run> queue) {
        while (!queue.isEmpty()) {
            queue.pollFirst().inQueue = false;
        }
    }

    public void resetAttempts() {
        this.attempts = 0;
    }

    public long getAttempts() {
        return this.attempts;
    }
}
