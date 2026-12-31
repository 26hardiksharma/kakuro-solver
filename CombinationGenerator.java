import  java.util.*;

public class CombinationGenerator {
    private record RunKey(int sum,int length) {}
    private static Map<RunKey,List<Set<Integer>>> combinations = new HashMap<>();

    private static void generateCombinations(int remainingSum,int start,int remainingCount,Set<Integer> current,List<Set<Integer>> result) {

        if(remainingSum < remainingCount) return;
        if(remainingCount == 0) {
            if(remainingSum == 0) {
                result.add(new HashSet<>(current));
            }
            return;
        }
        for(int i = start;i<10;i++) {
            current.add(i);
            generateCombinations(remainingSum-i, i+1, remainingCount-1, current, result);
            current.remove(i);
        }

    }

    public static void initialize() {
        for (int length = 1; length <= 9; length++) {
            for (int sum = 1; sum <= 45; sum++) {

                List<Set<Integer>> result = new ArrayList<>();

                generateCombinations(sum, 1, length, new HashSet<>(), result);
                
                combinations.put(new RunKey(sum, length),result);
            }
        }
    }

    public static List<Set<Integer>> getCombinations(int sum, int length) {
        return combinations.get(new RunKey(sum, length));
    }

}
