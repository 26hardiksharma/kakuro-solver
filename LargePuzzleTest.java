public class LargePuzzleTest {
    private static void verifySolution(Board board) {
        for (Run run : board.getAllRuns()) {
            int sum = 0;
            int mask = 0;
            for (Cell cell : run.getCells()) {
                if (cell.value < 1 || cell.value > 9) {
                    throw new AssertionError("Invalid digit in solved board: " + cell.value);
                }
                int bit = 1 << cell.value;
                if ((mask & bit) != 0) {
                    throw new AssertionError("Duplicate digit " + cell.value + " in run");
                }
                mask |= bit;
                sum += cell.value;
            }
            if (sum != run.getTargetSum()) {
                throw new AssertionError("Run sum " + sum + " != target " + run.getTargetSum());
            }
        }
    }

    public static void main(String[] args) {
        String[] pattern = {
            "....#...#....##",
            "...#.#..#......",
            "....#.##.......",
            "#.....#.......#",
            "...#.#......#..",
            "......#.#......",
            ".#....#.....#.#",
            "##.#.....#..##.",
            "#.#.#.....##...",
            "#....#.......##",
            ".......#....#..",
            ".....#.#.#.....",
            "..#.#........#.",
            "........#......",
            ".#.......#..#.."
        };

        int n = 16;
        int[][] solution = new int[n][n];

        Board board = new Board(n, n);

        // Construct the hidden solution for white cells.
        for (int r = 1; r < n; r++) {
            for (int c = 1; c < n; c++) {
                if (pattern[r - 1].charAt(c - 1) == '.') {
                    solution[r][c] = (r + c - 2) % 9 + 1;
                }
            }
        }

        // Configure all black cells and calculate their clues.
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                boolean black = r == 0 || c == 0;

                if (r > 0 && c > 0) {
                    black = pattern[r - 1].charAt(c - 1) == '#';
                }

                if (!black) continue;

                int acrossSum = 0;
                int downSum = 0;

                // Across clue
                for (int k = c + 1;
                     k < n && solution[r][k] != 0; k++) {
                    acrossSum += solution[r][k];
                }

                // Down clue
                for (int k = r + 1;
                     k < n && solution[k][c] != 0; k++) {
                    downSum += solution[k][c];
                }

                board.setBlackCell(r, c, acrossSum, downSum);
            }
        }

        board.initializeRuns();
        CombinationGenerator.initialize();

        Solver solver = new Solver(board);
        long start = System.nanoTime();

        if (solver.solveMRV()) {
            long elapsed = System.nanoTime() - start;
            verifySolution(board);

            System.out.println("Puzzle solved!");
            board.display();

            System.out.println("Time: " + elapsed / 1_000_000.0 + " ms");
        } else {
            System.out.println("No solution exists.");
        }

        System.out.println("Attempts: " + solver.getAttempts());
    }
}
