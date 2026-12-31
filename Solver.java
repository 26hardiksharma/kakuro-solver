public class Solver {
    private final Board board;

    public Solver(Board board) {
        this.board = board;
    }

    public boolean solve() {
        Cell cell = board.getEmptyCell();

        if(cell == null) {
            return true;
        }

        for(int i = 1;i<10;i++) {
            cell.value = i;
            if(cell.horizontalRun.isValid() && cell.verticalRun.isValid()) {
                if(solve()) return true;
            }
            cell.value = 0;
        }

        return false;
    }
}
