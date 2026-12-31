public class LargePuzzleTest {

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
        int mask = CombinationGenerator.getCombinations(10, 4).get(0);

        System.out.println("Mask: " + mask);
        System.out.println("Binary: " + Integer.toBinaryString(mask));

        int usedMask = 1 << 4;

        System.out.println(
            "Compatible: " + ((mask & usedMask) == usedMask)
        );
        Solver solver = new Solver(board);
        System.out.println("OK.");
        long start = System.nanoTime();

        if (solver.solveMRV()) {
            long elapsed = System.nanoTime() - start;

            System.out.println("Puzzle solved!");
            board.display();

            System.out.println(
                "Time: " + elapsed / 1_000_000.0 + " ms"
            );
        } else {
            System.out.println("No solution exists.");
        }

        System.out.println(solver.getAttempts());
    }
}