import java.util.*;

public class Run {
    static final int MAX_DIGIT_MASK_SIZE = 1 << (CombinationGenerator.MAX_DIGIT + 1);

    private final List<Cell> cells;
    private final Cell[] cellArray;
    private final int targetSum;

    public Run(List<Cell> cells, int targetSum) {
        this.cellArray = cells.toArray(new Cell[0]);
        this.cells = Collections.unmodifiableList(Arrays.asList(this.cellArray));
        this.targetSum = targetSum;
    }

    public List<Cell> getCells() {
        return cells;
    }

    Cell[] getCellArray() {
        return cellArray;
    }

    public int getTargetSum() {
        return targetSum;
    }

    public void displayRun() {
        System.out.println("Cells: " + this.cells.size());
        for (Cell c : cells) {
            c.display();
        }

        System.out.println("Target sum: " + this.getTargetSum());
    }

    /** Returns true if the current partial or complete assignment in this run can still reach targetSum. */
    public boolean isValid() {
        int sum = 0;
        int filledCells = 0;
        int usedMask = 0;

        for (Cell c : cellArray) {
            int val = c.value;
            if (val == 0) continue;
            if (val < 1 || val > CombinationGenerator.MAX_DIGIT) return false;

            int bit = 1 << val;
            if ((usedMask & bit) != 0) return false;

            usedMask |= bit;
            sum += val;
            filledCells++;

            if (sum > targetSum) return false;
        }

        int length = cellArray.length - filledCells;
        if (length == 0) return sum == targetSum;

        int remainingTarget = targetSum - sum;
        if (remainingTarget <= 0) return false;

        int[] combinations = CombinationGenerator.getCombinationMasks(remainingTarget, length);
        for (int combinationMask : combinations) {
            if ((combinationMask & usedMask) == 0) {
                return true;
            }
        }
        return false;
    }

    /** Returns a bitmask of all digits allowed in the remaining empty cells of this run. */
    public int getAllowedMask() {
        int sum = 0;
        int filledCells = 0;
        int usedMask = 0;

        for (Cell c : cellArray) {
            int val = c.value;
            if (val == 0) continue;
            if (val < 1 || val > CombinationGenerator.MAX_DIGIT) return 0;

            int bit = 1 << val;
            if ((usedMask & bit) != 0) return 0;

            usedMask |= bit;
            sum += val;
            filledCells++;

            if (sum > targetSum) return 0;
        }

        int length = cellArray.length - filledCells;
        if (length == 0 || targetSum <= sum) return 0;

        int[] combinations = CombinationGenerator.getCombinationMasks(targetSum - sum, length);
        int allowed = 0;
        for (int combinationMask : combinations) {
            if ((combinationMask & usedMask) == 0) {
                allowed |= combinationMask;
            }
        }
        return allowed;
    }

    private static boolean canMatchSkip(
            Cell[] emptyCells,
            int idx,
            int count,
            int skipIdx,
            int availMask,
            int[] deadStamp,
            int stamp) {
        if (idx == skipIdx) idx++;
        if (idx == count) return true;
        if (deadStamp[availMask] == stamp) return false;

        int choices = emptyCells[idx].candidatesMask & availMask;
        while (choices != 0) {
            int bit = choices & -choices;
            choices ^= bit;
            if (canMatchSkip(emptyCells, idx + 1, count, skipIdx, availMask ^ bit, deadStamp, stamp)) {
                return true;
            }
        }
        deadStamp[availMask] = stamp;
        return false;
    }

    /**
     * Analyzes this run against its empty cells' candidate masks using sum bounds and
     * exact combination-to-cell bipartite matching.
     * outResult receives {possibleMask, requiredMask, emptyCount, remainingTarget, sumMin, sumMax}.
     */
    boolean analyzeDomains(
            int[] outResult,
            Cell[] emptyBuf,
            int[] perCellAllowed,
            int[] deadStamp,
            int[] stampRef) {
        int sum = 0;
        int usedMask = 0;
        int emptyCount = 0;
        int emptyUnion = 0;
        int sumMin = 0;
        int sumMax = 0;

        for (Cell c : cellArray) {
            int val = c.value;
            if (val == 0) {
                if (emptyCount >= emptyBuf.length) {
                    throw new IllegalArgumentException(
                            "Run has more than " + emptyBuf.length + " empty cells, which exceeds standard Kakuro bounds.");
                }
                int m = c.candidatesMask;
                if (m == 0) return false;
                emptyBuf[emptyCount++] = c;
                emptyUnion |= m;
                sumMin += Integer.numberOfTrailingZeros(m);
                sumMax += 31 - Integer.numberOfLeadingZeros(m);
                continue;
            }
            if (val < 1 || val > CombinationGenerator.MAX_DIGIT) return false;

            int bit = 1 << val;
            if ((usedMask & bit) != 0) return false;

            usedMask |= bit;
            sum += val;
            if (sum > targetSum) return false;
        }

        if (emptyCount == 0) {
            outResult[0] = 0;
            outResult[1] = 0;
            outResult[2] = 0;
            return sum == targetSum;
        }

        int remainingTarget = targetSum - sum;
        if (remainingTarget < sumMin || remainingTarget > sumMax) return false;

        for (int i = 0; i < emptyCount; i++) {
            perCellAllowed[i] = 0;
        }

        int[] combinations = CombinationGenerator.getCombinationMasks(remainingTarget, emptyCount);
        int possibleMask = 0;
        int requiredMask = Cell.ALL_DIGITS_MASK;
        int feasibleCount = 0;

        for (int comb : combinations) {
            if ((comb & usedMask) != 0 || (comb & emptyUnion) != comb) {
                continue;
            }

            if (emptyCount == 1) {
                perCellAllowed[0] |= comb;
                possibleMask |= comb;
                requiredMask &= comb;
                feasibleCount++;
                continue;
            }

            int stamp = nextStamp(deadStamp, stampRef);
            if (!canMatchSkip(emptyBuf, 0, emptyCount, -1, comb, deadStamp, stamp)) {
                continue;
            }

            possibleMask |= comb;
            requiredMask &= comb;
            feasibleCount++;

            for (int i = 0; i < emptyCount; i++) {
                int cand = emptyBuf[i].candidatesMask & comb & ~perCellAllowed[i];
                while (cand != 0) {
                    int bit = cand & -cand;
                    cand ^= bit;
                    int innerStamp = nextStamp(deadStamp, stampRef);
                    if (canMatchSkip(emptyBuf, 0, emptyCount, i, comb ^ bit, deadStamp, innerStamp)) {
                        perCellAllowed[i] |= bit;
                    }
                }
            }
        }

        if (feasibleCount == 0) return false;

        outResult[0] = possibleMask;
        outResult[1] = requiredMask;
        outResult[2] = emptyCount;
        outResult[3] = remainingTarget;
        outResult[4] = sumMin;
        outResult[5] = sumMax;
        return true;
    }

    private static int nextStamp(int[] deadStamp, int[] stampRef) {
        int next = ++stampRef[0];
        if (next == Integer.MAX_VALUE) {
            Arrays.fill(deadStamp, 0);
            stampRef[0] = 1;
            return 1;
        }
        return next;
    }
}
