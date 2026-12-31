public class Test {
    private static final String[] PATTERN = {
        "#######",
        "#...#..",
        "#.#....",
        "#....#.",
        "##.....",
        "#..#...",
        "#......"
    };

    private static final int[][] SOLUTION = {
        {0, 0, 0, 0, 0, 0, 0},
        {0, 1, 2, 3, 0, 4, 5},
        {0, 2, 0, 1, 3, 4, 5},
        {0, 3, 4, 5, 6, 0, 1},
        {0, 0, 5, 6, 1, 2, 3},
        {0, 4, 3, 0, 2, 5, 6},
        {0, 5, 6, 4, 3, 1, 2}
    };

    public static void main(String[] args) {

        int rows = PATTERN.length;
        int cols = PATTERN[0].length();

        Board board = new Board(rows, cols);

        // Configure black cells and calculate their clues.
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {

                if (PATTERN[r].charAt(c) == '#') {

                    int acrossSum = 0;
                    int downSum = 0;

                    // Sum consecutive white cells to the right.
                    for (int j = c + 1;
                         j < cols && PATTERN[r].charAt(j) == '.';
                         j++) {
                        acrossSum += SOLUTION[r][j];
                    }

                    // Sum consecutive white cells below.
                    for (int i = r + 1;
                         i < rows && PATTERN[i].charAt(c) == '.';
                         i++) {
                        downSum += SOLUTION[i][c];
                    }

                    board.setBlackCell(r, c, acrossSum, downSum);
                }
            }
        }

        board.initializeRuns();
        CombinationGenerator.initialize();

        Solver solver = new Solver(board);

        long start = System.nanoTime();
        boolean solved = solver.solveMRV();
        long end = System.nanoTime();

        System.out.println("Solved: " + solved);
        System.out.println("Time: " + (end - start) / 1_000_000.0 + " ms");
        System.out.println("Attempts: " + solver.getAttempts());

        board.display();
    }
}