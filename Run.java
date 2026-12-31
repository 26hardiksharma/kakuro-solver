import java.util.*;

public class Run {
    private final List<Cell> cells;
    private final int targetSum;

    public Run(List<Cell> cells, int targetSum) {
        this.cells = cells;
        this.targetSum = targetSum;
    }

    public List<Cell> getCells() {
        return cells;
    }

    public int getTargetSum() {
        return targetSum;
    }

    public void displayRun() {
        System.out.println("Cells: "+this.cells.size());
        for(Cell c: cells) {
            c.display();
        }

        System.out.println("Target sum: "+this.getTargetSum());
    }

    public boolean isValid() {
        
        int sum = 0;
        int filledCells = 0;
        boolean[] seen = new boolean[10];

        for(Cell c: cells) {
            int val= c.value;
            if(val == 0) continue;
            if (val < 0 || val > 9) return false;

            if(seen[val]) return false;

            sum += val;
            seen[val] = true;
            filledCells++;

            if(sum>targetSum) return false;
        }

        if(filledCells== this.cells.size() && targetSum != sum) return false;
        
        // ....................................

        int remainingTarget = targetSum-sum;
        int length = cells.size() - filledCells;

        if(length == 0) return sum == targetSum;
        if(remainingTarget<=0) return false;
        System.out.println("Lookup: sum=" + remainingTarget + ", length=" + length);
        List<Set<Integer>> sets = CombinationGenerator.getCombinations(remainingTarget, length);

        for(Set<Integer> set: sets) {
            boolean compatible = true;
            for(int i: set) {
                if(seen[i]) {
                    compatible = false;
                    break;
                }
            }
            if(compatible) {
                return true;
            }
        }
        return false;
    }
}
