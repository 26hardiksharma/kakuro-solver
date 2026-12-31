public class UnsolvableTest {
    public static void main(String[] args) {
        Board board = new Board(4, 4);
        // Top-left black cell
        board.setBlackCell(0, 0, 0, 0);

        // Vertical clues
        for (int j = 1; j < 4; j++) {
            board.setBlackCell(0, j, 0, 6);
        }

        // Horizontal clues
        board.setBlackCell(1, 0, 6, 0);
        board.setBlackCell(2, 0, 6, 0);
        board.setBlackCell(3, 0, 7, 0);
        CombinationGenerator.initialize();
        board.initializeRuns();
        System.out.println(CombinationGenerator.getCombinations(5, 2));
        Solver solver = new Solver(board);

        if (solver.solve()) {
            System.out.println("Solution:");
            board.display();
        } else {
            System.out.println("No solution exists.");
        }
    }
}
