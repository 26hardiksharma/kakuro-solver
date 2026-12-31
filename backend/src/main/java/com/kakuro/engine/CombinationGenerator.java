package com.kakuro.engine;

import java.util.*;

public class CombinationGenerator {
    public static final int MAX_DIGIT = 9;
    public static final int MAX_SUM = 45;
    public static final int MAX_LENGTH = 9;
    private static final int[] EMPTY_MASKS = new int[0];

    private static final int[][][] COMBINATION_MASKS = new int[MAX_SUM + 1][MAX_LENGTH + 1][];
    @SuppressWarnings("unchecked")
    private static final List<Integer>[][] COMBINATION_LISTS = new List[MAX_SUM + 1][MAX_LENGTH + 1];
    private static volatile boolean initialized = false;

    private static void generateCombinations(
            int remainingSum,
            int start,
            int remainingCount,
            int currentMask,
            List<Integer> result) {
        if (remainingSum < remainingCount) return;
        if (remainingCount == 0) {
            if (remainingSum == 0) {
                result.add(currentMask);
            }
            return;
        }
        // Prune branches that cannot pick remainingCount distinct digits in 1..9.
        for (int i = start; i <= MAX_DIGIT - remainingCount + 1; i++) {
            if (i > remainingSum) break;
            generateCombinations(remainingSum - i, i + 1, remainingCount - 1, currentMask | (1 << i), result);
        }
    }

    /** Precomputes all distinct-digit combination bitmasks for sums 1..45 and lengths 1..9. */
    public static void initialize() {
        if (initialized) return;
        synchronized (CombinationGenerator.class) {
            if (initialized) return;
            for (int length = 1; length <= MAX_LENGTH; length++) {
                for (int sum = 1; sum <= MAX_SUM; sum++) {
                    List<Integer> result = new ArrayList<>();
                    generateCombinations(sum, 1, length, 0, result);

                    int[] masks = new int[result.size()];
                    for (int i = 0; i < result.size(); i++) {
                        masks[i] = result.get(i);
                    }

                    COMBINATION_MASKS[sum][length] = masks;
                    COMBINATION_LISTS[sum][length] = Collections.unmodifiableList(result);
                }
            }
            initialized = true;
        }
    }

    private static void ensureInitialized() {
        if (!initialized) {
            throw new IllegalStateException(
                    "CombinationGenerator has not been initialized. Call CombinationGenerator.initialize() first.");
        }
    }

    /** Returns primitive bitmask array for (sum, length), or empty array if out of bounds. */
    public static int[] getCombinationMasks(int sum, int length) {
        ensureInitialized();
        if (sum < 1 || sum > MAX_SUM || length < 1 || length > MAX_LENGTH) {
            return EMPTY_MASKS;
        }
        int[] masks = COMBINATION_MASKS[sum][length];
        return masks != null ? masks : EMPTY_MASKS;
    }

    /** Returns unmodifiable list of combination bitmasks for (sum, length), or empty list if out of bounds. */
    public static List<Integer> getCombinations(int sum, int length) {
        ensureInitialized();
        if (sum < 1 || sum > MAX_SUM || length < 1 || length > MAX_LENGTH) {
            return Collections.emptyList();
        }
        List<Integer> list = COMBINATION_LISTS[sum][length];
        return list != null ? list : Collections.emptyList();
    }
}
