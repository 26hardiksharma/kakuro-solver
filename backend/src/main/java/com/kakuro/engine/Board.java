package com.kakuro.engine;

import java.util.ArrayList;
import java.util.List;

public class Board {
    private final Cell[][] grid;
    private final int rows;
    private final int cols;

    private List<Run> horizontalRuns;
    private List<Run> verticalRuns;

    public Board(int rows, int cols) {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException("Board dimensions must be positive: " + rows + "x" + cols);
        }
        this.rows = rows;
        this.cols = cols;
        this.grid = new Cell[rows][cols];

        initialize();
    }

    public int getRows() {
        return this.rows;
    }

    public int getCols() {
        return this.cols;
    }

    private void initialize() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                grid[i][j] = new Cell();
            }
        }
    }

    public Cell getCell(int row, int col) {
        if (row < 0 || row >= rows || col < 0 || col >= cols) {
            throw new IndexOutOfBoundsException("Cell (" + row + ", " + col + ") out of bounds.");
        }
        return grid[row][col];
    }

    public void display() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                Cell cell = grid[i][j];

                if (cell.isBlack) {
                    System.out.print("# ");
                } else if (cell.value == 0) {
                    System.out.print(". ");
                } else {
                    System.out.print(cell.value + " ");
                }
            }
            System.out.println();
        }
    }

    public void setBlackCell(int row, int col, int acrossSum, int downSum) {
        if (row < 0 || row >= rows || col < 0 || col >= cols) {
            throw new IndexOutOfBoundsException("Cell (" + row + ", " + col + ") out of bounds.");
        }
        grid[row][col] = new Cell(true, 0, acrossSum, downSum);
        horizontalRuns = null;
        verticalRuns = null;
    }

    public List<Run> getHorizontalRuns() {
        List<Run> runs = new ArrayList<>();

        for (int i = 0; i < rows; i++) {
            for (int j = 1; j < cols; j++) {
                if (grid[i][j].isBlack || !grid[i][j - 1].isBlack) {
                    continue;
                }

                List<Cell> cells = new ArrayList<>();
                int k = j;

                while (k < cols && !grid[i][k].isBlack) {
                    cells.add(grid[i][k]);
                    k++;
                }

                int targetSum = grid[i][j - 1].acrossSum;

                if (!cells.isEmpty()) {
                    runs.add(new Run(cells, targetSum));
                }
            }
        }
        return runs;
    }

    public List<Run> getVerticalRuns() {
        List<Run> runs = new ArrayList<>();
        for (int j = 0; j < cols; j++) {
            for (int i = 1; i < rows; i++) {
                if (grid[i][j].isBlack || !grid[i - 1][j].isBlack) {
                    continue;
                }
                List<Cell> cells = new ArrayList<>();
                int k = i;

                while (k < rows && !grid[k][j].isBlack) {
                    cells.add(grid[k][j]);
                    k++;
                }
                int targetSum = grid[i - 1][j].downSum;
                if (!cells.isEmpty()) {
                    runs.add(new Run(cells, targetSum));
                }
            }
        }
        return runs;
    }

    public void initializeRuns() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                grid[i][j].horizontalRun = null;
                grid[i][j].verticalRun = null;
            }
        }

        horizontalRuns = getHorizontalRuns();
        verticalRuns = getVerticalRuns();

        for (Run run : horizontalRuns) {
            for (Cell cell : run.getCells()) {
                cell.horizontalRun = run;
            }
        }

        for (Run run : verticalRuns) {
            for (Cell cell : run.getCells()) {
                cell.verticalRun = run;
            }
        }

        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                Cell cell = grid[i][j];
                if (!cell.isBlack && (cell.horizontalRun == null || cell.verticalRun == null)) {
                    throw new IllegalStateException(
                            "White cell at (" + i + ", " + j + ") is missing a black clue border above or to the left.");
                }
            }
        }
    }

    public List<Run> getAllRuns() {
        List<Run> all = new ArrayList<>();
        if (horizontalRuns != null) all.addAll(horizontalRuns);
        if (verticalRuns != null) all.addAll(verticalRuns);
        return all;
    }

    public Cell getEmptyCell() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                Cell cell = grid[i][j];

                if (!cell.isBlack && cell.value == 0) {
                    return cell;
                }
            }
        }
        return null;
    }

    public int[][] toValueGrid() {
        int[][] result = new int[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                result[i][j] = grid[i][j].isBlack ? 0 : grid[i][j].value;
            }
        }
        return result;
    }
}
