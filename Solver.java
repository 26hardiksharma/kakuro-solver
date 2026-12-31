import java.util.*;

public class Solver {
    private record MRVResult(Cell cell, List<Integer> candidates) {}
    private final Board board;
    private long attempts = 0;
    public Solver(Board board) {
        this.board = board;
    }

    private MRVResult getMRVCell() {
        Cell candidate = null;
        List<Integer> finalCandidates = null;
        int minCount = Integer.MAX_VALUE;
        for(int i = 0;i<board.getRows();i++) {
            for(int j = 0;j<board.getCols();j++) {
                Cell c= board.getCell(i, j);

                if(c.isBlack || c.value != 0) continue;

                List<Integer> candidates = getCandidates(c);
                int size = candidates.size();
                if(size == 0) {
                    return new MRVResult(c, candidates);
                }

                if(size<minCount) {
                    minCount = size;
                    candidate = c;
                    finalCandidates = candidates;
                }
            }
        }
        return new MRVResult(candidate, finalCandidates);
    }

    private List<Integer> getCandidates(Cell cell) {

        List<Integer> l = new ArrayList<>();

        for(int i = 1;i<10;i++) {
            cell.value = i;
            if(cell.horizontalRun.isValid() && cell.verticalRun.isValid()) {
                l.add(i);
            }
            cell.value = 0;
        }

        return l;
    }
    public boolean solve() {
        // MRVResult result = getMRVCell();
        // if(result.cell == null) return true;
        // if(result.candidateCount == 0) return false;

        // Cell cell = result.cell();

        Cell cell = board.getEmptyCell();
        if(cell == null) return true;
        for(int i = 1;i<10;i++) {
            attempts++;
            cell.value = i;
            if(cell.horizontalRun.isValid() && cell.verticalRun.isValid()) {
                if(solve()) return true;
            }
            cell.value = 0;
        }

        return false;
    }
    public boolean solveMRV() {
        MRVResult result = getMRVCell();
        if(result.cell == null) return true;
        if(result.candidates.isEmpty()) return false;

        Cell cell = result.cell();

        for(int i: result.candidates()) {
            attempts++;
            cell.value = i;
            if(solveMRV()) return true;
            cell.value = 0;
        }

        return false;
    }

    public void resetAttempts() {
        this.attempts= 0;
    }

    public long getAttempts() {
        return this.attempts;
    }
}
