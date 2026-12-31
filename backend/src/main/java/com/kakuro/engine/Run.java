package com.kakuro.engine;

import java.util.*;

public class Run {
    static final int MAX_DIGIT_MASK_SIZE = 1 << (CombinationGenerator.MAX_DIGIT + 1);

    private final List<Cell> cells;
    private final Cell[] cellArray;
    private final int targetSum;

    public Run(List<Cell> cells, int targetSum) {
        if (targetSum < 0) {
            throw new IllegalArgumentException("Target sum cannot be negative: " + targetSum);
        }
        this.cellArray = cells.toArray(new Cell[0]);
        Set<Cell> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Cell c : this.cellArray) {
            if (c == null) {
                throw new IllegalArgumentException("Run cannot contain null cells.");
            }
            if (!seen.add(c)) {
                throw new IllegalArgumentException("Run cannot contain duplicate cell references.");
            }
        }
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

    /**
     * Computes {sum, filledCells, usedMask} for this run, returning false on invalid/duplicate values
     * or if sum already exceeds targetSum.
     */
    private boolean computeRunState(int[] outState) {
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

        outState[0] = sum;
        outState[1] = filledCells;
        outState[2] = usedMask;
        return true;
    }

    /** Returns true if the current partial or complete assignment in this run can still reach targetSum. */
    public boolean isValid() {
        int[] state = new int[3];
        if (!computeRunState(state)) return false;

        int sum = state[0];
        int filledCells = state[1];
        int usedMask = state[2];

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
        int[] state = new int[3];
        if (!computeRunState(state)) return 0;

        int sum = state[0];
        int filledCells = state[1];
        int usedMask = state[2];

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
            int[] emptyMasks,
            int idx,
            int count,
            int skipIdx,
            int availMask,
            int[] deadStamp,
            int stamp) {
        if (idx == skipIdx) idx++;
        if (idx == count) return true;
        if (deadStamp[availMask] == stamp) return false;

        int choices = emptyMasks[idx] & availMask;
        while (choices != 0) {
            int bit = choices & -choices;
            choices ^= bit;
            if (canMatchSkip(emptyMasks, idx + 1, count, skipIdx, availMask ^ bit, deadStamp, stamp)) {
                return true;
            }
        }
        deadStamp[availMask] = stamp;
        return false;
    }

    /**
     * Analyzes this run against solver-managed candidate masks using sum bounds and
     * exact combination-to-cell bipartite matching (ordered smallest-domain-first).
     * outResult receives {possibleMask, requiredMask, emptyCount, remainingTarget, sumMin, sumMax}.
     */
    boolean analyzeDomains(
            int[] candidateMasks,
            IdentityHashMap<Cell, Integer> cellIds,
            int[] outResult,
            Cell[] emptyBuf,
            int[] emptyMasks,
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
                int m = candidateMasks[cellIds.get(c)];
                if (m == 0) return false;
                emptyBuf[emptyCount] = c;
                emptyMasks[emptyCount] = m;
                emptyCount++;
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

        // Sort empty cells smallest-domain-first (insertion sort; emptyCount <= 9)
        // so canMatchSkip prunes tighter while keeping a fixed index order for deadStamp.
        for (int i = 1; i < emptyCount; i++) {
            Cell keyCell = emptyBuf[i];
            int keyMask = emptyMasks[i];
            int keyBits = Integer.bitCount(keyMask);
            int j = i - 1;
            while (j >= 0 && Integer.bitCount(emptyMasks[j]) > keyBits) {
                emptyBuf[j + 1] = emptyBuf[j];
                emptyMasks[j + 1] = emptyMasks[j];
                j--;
            }
            emptyBuf[j + 1] = keyCell;
            emptyMasks[j + 1] = keyMask;
        }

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
            if (!canMatchSkip(emptyMasks, 0, emptyCount, -1, comb, deadStamp, stamp)) {
                continue;
            }

            possibleMask |= comb;
            requiredMask &= comb;
            feasibleCount++;

            for (int i = 0; i < emptyCount; i++) {
                int cand = emptyMasks[i] & comb & ~perCellAllowed[i];
                while (cand != 0) {
                    int bit = cand & -cand;
                    cand ^= bit;
                    int innerStamp = nextStamp(deadStamp, stampRef);
                    if (canMatchSkip(emptyMasks, 0, emptyCount, i, comb ^ bit, deadStamp, innerStamp)) {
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
