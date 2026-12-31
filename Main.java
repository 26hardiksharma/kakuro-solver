import java.util.ArrayList;
import java.util.List;

public class Main {

    public static Run createRun(int target, int... values) {
        List<Cell> cells = new ArrayList<>();

        for (int value : values) {
            cells.add(new Cell(false, value, 0, 0));
        }

        return new Run(cells, target);
    }
    public static void main(String[] args) {

        Board board = new Board(7, 7);
        // Top-left black cell
        board.setBlackCell(0, 0, 0, 0);

        // Top row: vertical clues
        for (int j = 1; j < 7; j++) {
            board.setBlackCell(0, j, 0, 21);
        }

        // Left column: horizontal clues
        for (int i = 1; i < 7; i++) {
            board.setBlackCell(i, 0, 21, 0);
        }
        CombinationGenerator.initialize();
        board.initializeRuns();

        board.display();

        Solver solver = new Solver(board);

        if (solver.solve()) {
            System.out.println("\nSolution:");
            board.display();
        } else {
            System.out.println("No solution exists.");
        }
            
    }

}