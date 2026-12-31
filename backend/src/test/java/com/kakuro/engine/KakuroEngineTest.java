package com.kakuro.engine;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KakuroEngineTest {
    @BeforeAll
    static void init() {
        CombinationGenerator.initialize();
    }

    private static void assertValidSolution(Board board) {
        for (Run run : board.getAllRuns()) {
            int sum = 0;
            int mask = 0;
            for (Cell cell : run.getCells()) {
                assertTrue(cell.value >= 1 && cell.value <= 9, "Cell value out of range: " + cell.value);
                int bit = 1 << cell.value;
                assertEquals(0, mask & bit, "Duplicate digit " + cell.value + " in run");
                mask |= bit;
                sum += cell.value;
            }
            assertEquals(run.getTargetSum(), sum, "Run sum mismatch");
            assertTrue(run.isValid(), "Run should report valid");
        }
    }

    @Test
    void combinationGeneratorBoundsAndImmutability() {
        assertEquals(List.of(0b1111111110), CombinationGenerator.getCombinations(45, 9));
        assertTrue(CombinationGenerator.getCombinations(100, 4).isEmpty());
        assertEquals(0, CombinationGenerator.getCombinationMasks(10, 12).length);
        assertThrows(UnsupportedOperationException.class,
                () -> CombinationGenerator.getCombinations(10, 4).add(1));
    }

    @Test
    void boardValidationAndRunInvalidation() {
        assertThrows(IllegalArgumentException.class, () -> new Board(0, 5));
        assertThrows(IllegalArgumentException.class, () -> new Board(5, -1));

        Board board = new Board(3, 3);
        assertThrows(IndexOutOfBoundsException.class, () -> board.getCell(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> board.setBlackCell(-1, 0, 0, 0));
        assertThrows(IllegalStateException.class, board::initializeRuns);
    }

    @Test
    void runValidationAndImmutability() {
        Cell dup = new Cell();
        assertThrows(IllegalArgumentException.class, () -> new Run(Arrays.asList(dup, dup), 5));
        assertThrows(IllegalArgumentException.class, () -> new Run(List.of(new Cell()), -1));

        List<Cell> src = new ArrayList<>(List.of(new Cell(), new Cell()));
        Run run = new Run(src, 3);
        src.add(new Cell());
        assertEquals(2, run.getCells().size());
        assertThrows(UnsupportedOperationException.class, () -> run.getCells().add(new Cell()));
        assertEquals((1 << 1) | (1 << 2), run.getAllowedMask());
    }

    @Test
    void solvesSingleCellAndMaxSumRun() {
        Board single = new Board(2, 2);
        single.setBlackCell(0, 0, 0, 0);
        single.setBlackCell(0, 1, 0, 7);
        single.setBlackCell(1, 0, 7, 0);
        single.initializeRuns();

        Solver s1 = new Solver(single);
        assertTrue(s1.solveMRV());
        assertEquals(7, single.getCell(1, 1).value);
        assertValidSolution(single);

        Board maxSum = new Board(2, 10);
        maxSum.setBlackCell(0, 0, 0, 0);
        maxSum.setBlackCell(1, 0, 45, 0);
        for (int j = 1; j < 10; j++) {
            maxSum.setBlackCell(0, j, 0, j);
        }
        maxSum.initializeRuns();

        Solver s2 = new Solver(maxSum);
        assertTrue(s2.solveMRV());
        assertValidSolution(maxSum);
        for (int j = 1; j < 10; j++) {
            assertEquals(j, maxSum.getCell(1, j).value);
        }
    }

    @Test
    void solves7x7PuzzleAndRespectsPrefilled() {
        String[] pattern = {
                "#######",
                "#...#..",
                "#.#....",
                "#....#.",
                "##.....",
                "#..#...",
                "#......"
        };
        int[][] solution = {
                {0, 0, 0, 0, 0, 0, 0},
                {0, 1, 2, 3, 0, 4, 5},
                {0, 2, 0, 1, 3, 6, 7},
                {0, 3, 4, 5, 6, 0, 1},
                {0, 0, 5, 6, 1, 2, 3},
                {0, 4, 3, 0, 2, 5, 6},
                {0, 5, 6, 4, 7, 1, 2}
        };

        Board board = new Board(7, 7);
        for (int r = 0; r < 7; r++) {
            for (int c = 0; c < 7; c++) {
                if (pattern[r].charAt(c) != '#') continue;
                int across = 0;
                int down = 0;
                for (int j = c + 1; j < 7 && pattern[r].charAt(j) == '.'; j++) across += solution[r][j];
                for (int i = r + 1; i < 7 && pattern[i].charAt(c) == '.'; i++) down += solution[i][c];
                board.setBlackCell(r, c, across, down);
            }
        }
        board.getCell(1, 1).value = 1;
        board.initializeRuns();

        Solver solver = new Solver(board);
        assertTrue(solver.solveMRV());
        assertEquals(1, board.getCell(1, 1).value);
        assertValidSolution(board);
    }

    @Test
    void solves16x16Puzzle() {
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
        for (int r = 1; r < n; r++) {
            for (int c = 1; c < n; c++) {
                if (pattern[r - 1].charAt(c - 1) == '.') {
                    solution[r][c] = (r + c - 2) % 9 + 1;
                }
            }
        }
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                boolean black = r == 0 || c == 0 || pattern[r - 1].charAt(c - 1) == '#';
                if (!black) continue;
                int across = 0;
                int down = 0;
                for (int k = c + 1; k < n && solution[r][k] != 0; k++) across += solution[r][k];
                for (int k = r + 1; k < n && solution[k][c] != 0; k++) down += solution[k][c];
                board.setBlackCell(r, c, across, down);
            }
        }
        board.initializeRuns();

        Solver solver = new Solver(board);
        assertTrue(solver.solveMRV());
        assertValidSolution(board);
    }

    @Test
    void countsSolutionsAndRestoresBoard() {
        // Unsolvable
        Board unsolvable = new Board(4, 4);
        unsolvable.setBlackCell(0, 0, 0, 0);
        for (int j = 1; j < 4; j++) unsolvable.setBlackCell(0, j, 0, 6);
        unsolvable.setBlackCell(1, 0, 6, 0);
        unsolvable.setBlackCell(2, 0, 6, 0);
        unsolvable.setBlackCell(3, 0, 7, 0);
        unsolvable.initializeRuns();
        assertEquals(0, new Solver(unsolvable).countSolutions(2));
        assertFalse(new Solver(unsolvable).solveMRV());
        assertEquals(0, unsolvable.getCell(1, 1).value);

        // Unique 1x1
        Board unique = new Board(2, 2);
        unique.setBlackCell(0, 0, 0, 0);
        unique.setBlackCell(0, 1, 0, 5);
        unique.setBlackCell(1, 0, 5, 0);
        unique.initializeRuns();
        assertEquals(1, new Solver(unique).countSolutions(2));
        assertEquals(0, unique.getCell(1, 1).value);

        // Non-unique 2x2
        Board multi = new Board(3, 3);
        multi.setBlackCell(0, 0, 0, 0);
        multi.setBlackCell(0, 1, 0, 3);
        multi.setBlackCell(0, 2, 0, 3);
        multi.setBlackCell(1, 0, 3, 0);
        multi.setBlackCell(2, 0, 3, 0);
        multi.initializeRuns();
        assertEquals(2, new Solver(multi).countSolutions(2));
        assertEquals(0, multi.getCell(1, 1).value);
    }

    @Test
    void abortsWhenAttemptLimitExceeded() {
        Board board = new Board(7, 7);
        board.setBlackCell(0, 0, 0, 0);
        for (int j = 1; j < 7; j++) board.setBlackCell(0, j, 0, 21);
        for (int i = 1; i < 7; i++) board.setBlackCell(i, 0, 21, 0);
        board.initializeRuns();

        Solver solver = new Solver(board);
        assertFalse(solver.solveMRV(1));
        assertTrue(solver.wasAborted());
        for (int i = 1; i < 7; i++) {
            for (int j = 1; j < 7; j++) {
                assertEquals(0, board.getCell(i, j).value);
            }
        }
    }

    @Test
    void generatesSolvableBoardsForAllDifficulties() {
        KakuroGenerator generator = new KakuroGenerator(new java.util.Random(42L));

        for (KakuroGenerator.Difficulty diff : KakuroGenerator.Difficulty.values()) {
            KakuroGenerator.GeneratedPuzzle puzzle =
                    generator.generate(diff.defaultSize, diff.defaultSize, diff);
            Board board = puzzle.board();
            assertEquals(diff.defaultSize, board.getRows());
            assertEquals(diff.defaultSize, board.getCols());

            // Board should be cleared (all white cells empty) and solvable
            for (int r = 0; r < board.getRows(); r++) {
                for (int c = 0; c < board.getCols(); c++) {
                    if (!board.getCell(r, c).isBlack) {
                        assertEquals(0, board.getCell(r, c).value);
                    }
                }
            }
            for (Run run : board.getAllRuns()) {
                assertTrue(run.getCells().size() >= 2 && run.getCells().size() <= 9);
            }

            // Ensure no interior row or column is a solid wall of black cells
            for (int r = 1; r < board.getRows(); r++) {
                boolean allBlack = true;
                for (int c = 1; c < board.getCols(); c++) {
                    if (!board.getCell(r, c).isBlack) allBlack = false;
                }
                assertFalse(allBlack, "Interior row " + r + " should not be completely black");
            }
            for (int c = 1; c < board.getCols(); c++) {
                boolean allBlack = true;
                for (int r = 1; r < board.getRows(); r++) {
                    if (!board.getCell(r, c).isBlack) allBlack = false;
                }
                assertFalse(allBlack, "Interior col " + c + " should not be completely black");
            }

            if (diff == KakuroGenerator.Difficulty.MEDIUM) {
                System.out.println("Sample generated MEDIUM 7x7 layout:");
                board.display();
            }

            Solver solver = new Solver(board);
            assertTrue(solver.solveMRV(200_000L), "Generated " + diff + " board should be solvable");
            assertValidSolution(board);
        }

        assertThrows(IllegalArgumentException.class,
                () -> generator.generate(2, 2, KakuroGenerator.Difficulty.EASY));
        assertThrows(IllegalArgumentException.class,
                () -> generator.generate(15, 15, KakuroGenerator.Difficulty.HARD));
    }

    @Test
    void generatesQuicklySolvable12x12HardBoard() {
        KakuroGenerator generator = new KakuroGenerator(new java.util.Random(7L));
        KakuroGenerator.GeneratedPuzzle puzzle =
                generator.generate(12, 12, KakuroGenerator.Difficulty.HARD);
        Board board = puzzle.board();

        Solver solver = new Solver(board);
        assertTrue(solver.solveMRV(1_000_000L), "12x12 HARD board should solve within attempt budget");
        assertValidSolution(board);
    }
}
