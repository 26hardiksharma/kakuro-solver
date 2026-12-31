package com.kakuro.engine;

import java.util.*;

public class Solver {
    private static final class Trail {
        Cell[] cells = new Cell[256];
        int[] cellIds = new int[256];
        int[] prevValues = new int[256];
        int[] prevMasks = new int[256];
        int size = 0;

        void record(Cell c, int id, int prevValue, int prevMask) {
            if (size == cells.length) {
                int newCap = cells.length * 2;
                cells = Arrays.copyOf(cells, newCap);
                cellIds = Arrays.copyOf(cellIds, newCap);
                prevValues = Arrays.copyOf(prevValues, newCap);
                prevMasks = Arrays.copyOf(prevMasks, newCap);
            }
            cells[size] = c;
            cellIds[size] = id;
            prevValues[size] = prevValue;
            prevMasks[size] = prevMask;
            size++;
        }

        void undoTo(int checkpoint, SearchContext ctx) {
            while (size > checkpoint) {
                size--;
                Cell c = cells[size];
                int id = cellIds[size];
                int prevVal = prevValues[size];
                if (c.value != 0 && prevVal == 0) {
                    ctx.runEmpty[ctx.runIds.get(c.horizontalRun)]++;
                    ctx.runEmpty[ctx.runIds.get(c.verticalRun)]++;
                }
                c.value = prevVal;
                ctx.candidateMasks[id] = prevMasks[size];
            }
        }
    }

    private static final class RunQueue {
        private final ArrayDeque<Run> queue = new ArrayDeque<>();
        private final Set<Run> inQueue = Collections.newSetFromMap(new IdentityHashMap<>());

        void enqueue(Run run) {
            if (run != null && inQueue.add(run)) {
                queue.addLast(run);
            }
        }

        Run poll() {
            Run run = queue.pollFirst();
            if (run != null) {
                inQueue.remove(run);
            }
            return run;
        }

        boolean isEmpty() {
            return queue.isEmpty();
        }

        void clear() {
            queue.clear();
            inQueue.clear();
        }
    }

    private static final class SearchContext {
        final Cell[] whiteCells;
        final IdentityHashMap<Cell, Integer> cellIds = new IdentityHashMap<>();
        final int[] candidateMasks;
        final IdentityHashMap<Run, Integer> runIds = new IdentityHashMap<>();
        final List<Run> allRuns;
        final int[] runEmpty;
        final int[] runLength;
        final Trail trail = new Trail();
        final RunQueue queue = new RunQueue();
        final int[] runInfo = new int[6];
        final Cell[] emptyBuf = new Cell[CombinationGenerator.MAX_LENGTH];
        final int[] emptyMasks = new int[CombinationGenerator.MAX_LENGTH];
        final int[] perCellAllowed = new int[CombinationGenerator.MAX_LENGTH];
        final int[] deadStamp = new int[Run.MAX_DIGIT_MASK_SIZE];
        final int[] stampRef = {0};
        final long maxAttempts;
        boolean aborted = false;

        SearchContext(List<Cell> whiteList, List<Run> allRuns, long maxAttempts) {
            this.whiteCells = whiteList.toArray(new Cell[0]);
            this.candidateMasks = new int[this.whiteCells.length];
            this.allRuns = allRuns;
            this.runEmpty = new int[allRuns.size()];
            this.runLength = new int[allRuns.size()];
            this.maxAttempts = maxAttempts;

            for (int i = 0; i < this.whiteCells.length; i++) {
                Cell c = this.whiteCells[i];
                cellIds.put(c, i);
                candidateMasks[i] = (c.value == 0) ? Cell.ALL_DIGITS_MASK : (1 << c.value);
            }

            for (int i = 0; i < allRuns.size(); i++) {
                Run run = allRuns.get(i);
                runIds.put(run, i);
                Cell[] arr = run.getCellArray();
                runLength[i] = arr.length;
                int empty = 0;
                for (Cell c : arr) {
                    if (c.value == 0) empty++;
                }
                runEmpty[i] = empty;
            }
        }

        void setMask(Cell c, int newMask) {
            int id = cellIds.get(c);
            int prevMask = candidateMasks[id];
            if (newMask == prevMask) return;
            trail.record(c, id, c.value, prevMask);
            candidateMasks[id] = newMask;
            queue.enqueue(c.horizontalRun);
            queue.enqueue(c.verticalRun);
        }

        void assign(Cell c, int digit, int bit) {
            int id = cellIds.get(c);
            int prevVal = c.value;
            int prevMask = candidateMasks[id];
            trail.record(c, id, prevVal, prevMask);
            if (prevVal == 0) {
                runEmpty[runIds.get(c.horizontalRun)]--;
                runEmpty[runIds.get(c.verticalRun)]--;
            }
            c.value = digit;
            candidateMasks[id] = bit;
            queue.enqueue(c.horizontalRun);
            queue.enqueue(c.verticalRun);
        }
    }

    private final Board board;
    private long attempts = 0;
    private boolean lastAborted = false;

    public Solver(Board board) {
        this.board = board;
    }

    public boolean wasAborted() {
        return lastAborted;
    }

    private List<Cell> collectValidatedWhiteCells() {
        List<Cell> whiteList = new ArrayList<>();
        for (int i = 0; i < board.getRows(); i++) {
            for (int j = 0; j < board.getCols(); j++) {
                Cell c = board.getCell(i, j);
                if (c.isBlack) continue;
                if (c.horizontalRun == null || c.verticalRun == null) {
                    throw new IllegalStateException("Board runs must be initialized before solving.");
                }
                if (c.value < 0 || c.value > CombinationGenerator.MAX_DIGIT) {
                    return null;
                }
                whiteList.add(c);
            }
        }
        return whiteList;
    }

    public boolean solve() {
        attempts = 0;
        lastAborted = false;
        List<Cell> whiteCells = collectValidatedWhiteCells();
        if (whiteCells == null) return false;
        for (Cell c : whiteCells) {
            if (c.value != 0 && (!c.horizontalRun.isValid() || !c.verticalRun.isValid())) {
                return false;
            }
        }
        return solveSimple();
    }

    private boolean solveSimple() {
        Cell cell = board.getEmptyCell();
        if (cell == null) return true;

        for (int i = 1; i <= CombinationGenerator.MAX_DIGIT; i++) {
            attempts++;
            cell.value = i;
            if (cell.horizontalRun.isValid() && cell.verticalRun.isValid()) {
                if (solveSimple()) return true;
            }
            cell.value = 0;
        }
        return false;
    }

    public boolean solveMRV() {
        return solveMRV(Long.MAX_VALUE);
    }

    public boolean solveMRV(long maxAttempts) {
        attempts = 0;
        lastAborted = false;
        List<Cell> whiteList = collectValidatedWhiteCells();
        if (whiteList == null) return false;

        SearchContext ctx = new SearchContext(whiteList, board.getAllRuns(), maxAttempts);
        try {
            for (Run run : ctx.allRuns) {
                ctx.queue.enqueue(run);
            }

            if (!propagate(ctx)) {
                ctx.trail.undoTo(0, ctx);
                return false;
            }

            List<Cell[]> components = buildComponents(ctx.whiteCells);
            components.sort(Comparator.comparingInt(Solver::countEmptyCells));

            for (Cell[] component : components) {
                if (!searchMRV(component, ctx)) {
                    lastAborted = ctx.aborted;
                    ctx.trail.undoTo(0, ctx);
                    return false;
                }
            }
            return true;
        } finally {
            ctx.queue.clear();
        }
    }

    public int countSolutions(int limit) {
        if (limit <= 0) return 0;
        attempts = 0;
        lastAborted = false;

        List<Cell> whiteList = collectValidatedWhiteCells();
        if (whiteList == null) return 0;

        SearchContext ctx = new SearchContext(whiteList, board.getAllRuns(), Long.MAX_VALUE);
        try {
            for (Run run : ctx.allRuns) {
                ctx.queue.enqueue(run);
            }

            if (!propagate(ctx)) {
                return 0;
            }

            List<Cell[]> components = buildComponents(ctx.whiteCells);
            components.sort(Comparator.comparingInt(Solver::countEmptyCells));

            long total = 1;
            for (Cell[] component : components) {
                int cp = ctx.trail.size;
                int compCount = countComponentSolutions(component, ctx, limit);
                ctx.trail.undoTo(cp, ctx);
                if (compCount == 0) return 0;
                total = Math.min(limit, total * compCount);
            }
            return (int) total;
        } finally {
            ctx.trail.undoTo(0, ctx);
            ctx.queue.clear();
        }
    }

    private boolean searchMRV(Cell[] component, SearchContext ctx) {
        Cell cell = selectMRVCell(component, ctx);
        if (cell == null) return true;

        int id = ctx.cellIds.get(cell);
        int mask = ctx.candidateMasks[id];
        if (mask == 0) return false;

        int checkpoint = ctx.trail.size;

        while (mask != 0) {
            if (attempts >= ctx.maxAttempts) {
                ctx.aborted = true;
                return false;
            }

            int bit = mask & -mask;
            mask ^= bit;

            attempts++;
            ctx.assign(cell, Integer.numberOfTrailingZeros(bit), bit);

            if (propagate(ctx) && searchMRV(component, ctx)) {
                return true;
            }

            ctx.trail.undoTo(checkpoint, ctx);
            if (ctx.aborted) return false;
        }

        return false;
    }

    private int countComponentSolutions(Cell[] component, SearchContext ctx, int limit) {
        Cell cell = selectMRVCell(component, ctx);
        if (cell == null) return 1;

        int id = ctx.cellIds.get(cell);
        int mask = ctx.candidateMasks[id];
        if (mask == 0) return 0;

        int found = 0;
        int checkpoint = ctx.trail.size;

        while (mask != 0 && found < limit) {
            int bit = mask & -mask;
            mask ^= bit;

            attempts++;
            ctx.assign(cell, Integer.numberOfTrailingZeros(bit), bit);

            if (propagate(ctx)) {
                found += countComponentSolutions(component, ctx, limit - found);
            }

            ctx.trail.undoTo(checkpoint, ctx);
        }

        return found;
    }

    private boolean propagate(SearchContext ctx) {
        while (!ctx.queue.isEmpty()) {
            Run run = ctx.queue.poll();

            if (!run.analyzeDomains(
                    ctx.candidateMasks,
                    ctx.cellIds,
                    ctx.runInfo,
                    ctx.emptyBuf,
                    ctx.emptyMasks,
                    ctx.perCellAllowed,
                    ctx.deadStamp,
                    ctx.stampRef)) {
                ctx.queue.clear();
                return false;
            }

            int emptyCount = ctx.runInfo[2];
            if (emptyCount == 0) continue;

            int requiredMask = ctx.runInfo[1];
            int remTarget = ctx.runInfo[3];
            int sumMin = ctx.runInfo[4];
            int sumMax = ctx.runInfo[5];
            Cell[] emptyBuf = ctx.emptyBuf;

            for (int i = 0; i < emptyCount; i++) {
                Cell c = emptyBuf[i];
                int m = ctx.candidateMasks[ctx.cellIds.get(c)];
                int minC = Integer.numberOfTrailingZeros(m);
                int maxC = 31 - Integer.numberOfLeadingZeros(m);
                int lo = Math.max(1, remTarget - (sumMax - maxC));
                int hi = Math.min(CombinationGenerator.MAX_DIGIT, remTarget - (sumMin - minC));
                if (lo > hi) {
                    ctx.queue.clear();
                    return false;
                }
                int boundsMask = ((1 << (hi + 1)) - 1) ^ ((1 << lo) - 1);
                int narrowed = m & ctx.perCellAllowed[i] & boundsMask;
                if (narrowed == 0) {
                    ctx.queue.clear();
                    return false;
                }
                if (narrowed != m) {
                    ctx.setMask(c, narrowed);
                }
            }

            if (emptyCount >= 3) {
                for (int i = 0; i < emptyCount; i++) {
                    Cell a = emptyBuf[i];
                    if (a.value != 0) continue;
                    int pairMask = ctx.candidateMasks[ctx.cellIds.get(a)];
                    if (Integer.bitCount(pairMask) != 2) continue;

                    for (int j = i + 1; j < emptyCount; j++) {
                        Cell b = emptyBuf[j];
                        if (b.value != 0 || ctx.candidateMasks[ctx.cellIds.get(b)] != pairMask) continue;

                        int inv = ~pairMask;
                        for (int k = 0; k < emptyCount; k++) {
                            if (k == i || k == j) continue;
                            Cell other = emptyBuf[k];
                            if (other.value != 0) continue;
                            int otherMask = ctx.candidateMasks[ctx.cellIds.get(other)];
                            if ((otherMask & pairMask) != 0) {
                                int narrowed = otherMask & inv;
                                if (narrowed == 0) {
                                    ctx.queue.clear();
                                    return false;
                                }
                                ctx.setMask(other, narrowed);
                            }
                        }
                    }
                }
            }

            int req = requiredMask;
            while (req != 0) {
                int bit = req & -req;
                req ^= bit;

                Cell unique = null;
                int uniqueMask = 0;
                int matchCount = 0;
                for (int i = 0; i < emptyCount; i++) {
                    Cell c = emptyBuf[i];
                    if (c.value != 0) continue;
                    int m = ctx.candidateMasks[ctx.cellIds.get(c)];
                    if ((m & bit) != 0) {
                        unique = c;
                        uniqueMask = m;
                        matchCount++;
                        if (matchCount > 1) break;
                    }
                }
                if (matchCount == 0) {
                    ctx.queue.clear();
                    return false;
                }
                if (matchCount == 1 && uniqueMask != bit) {
                    ctx.setMask(unique, bit);
                }
            }

            int assignedInPass = 0;
            for (int i = 0; i < emptyCount; i++) {
                Cell c = emptyBuf[i];
                if (c.value != 0) continue;
                int bit = ctx.candidateMasks[ctx.cellIds.get(c)];
                if (Integer.bitCount(bit) == 1) {
                    if ((assignedInPass & bit) != 0) {
                        ctx.queue.clear();
                        return false;
                    }
                    assignedInPass |= bit;
                    ctx.assign(c, Integer.numberOfTrailingZeros(bit), bit);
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

    private static int countEmptyCells(Cell[] cells) {
        int count = 0;
        for (Cell c : cells) {
            if (c.value == 0) count++;
        }
        return count;
    }

    private Cell selectMRVCell(Cell[] whiteCells, SearchContext ctx) {
        Cell best = null;
        int minCount = Integer.MAX_VALUE;
        int bestScore = Integer.MAX_VALUE;

        for (Cell c : whiteCells) {
            if (c.value != 0) continue;
            int id = ctx.cellIds.get(c);
            int count = Integer.bitCount(ctx.candidateMasks[id]);
            if (count == 0) return c;

            int hId = ctx.runIds.get(c.horizontalRun);
            int vId = ctx.runIds.get(c.verticalRun);
            int hE = ctx.runEmpty[hId];
            int vE = ctx.runEmpty[vId];
            int hFilled = ctx.runLength[hId] - hE;
            int vFilled = ctx.runLength[vId] - vE;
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

    public void resetAttempts() {
        this.attempts = 0;
    }

    public long getAttempts() {
        return this.attempts;
    }
}
