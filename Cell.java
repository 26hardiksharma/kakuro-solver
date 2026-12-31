public class Cell {
    static final int ALL_DIGITS_MASK = 0b1111111110; // Bits 1..9

    boolean isBlack = false;
    int value = 0;
    int acrossSum = 0;
    int downSum = 0;
    int candidatesMask = ALL_DIGITS_MASK;

    Run horizontalRun;
    Run verticalRun;

    public Cell() {
    }

    public Cell(boolean isBlack, int value, int acrossSum, int downSum) {
        this.isBlack = isBlack;
        this.value = value;
        this.acrossSum = acrossSum;
        this.downSum = downSum;
    }

    public void display(Cell[][] board) {
        int m = board.length;
        int n = board[0].length;

        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                Cell c = board[i][j];

                if (c.isBlack) {
                    System.out.print("# ");
                } else if (c.value == 0) {
                    System.out.print(". ");
                } else {
                    System.out.print(c.value + " ");
                }
            }

            System.out.println();
        }
    }

    public void display() {
        System.out.println(this.isBlack + " " + this.value + " " + this.acrossSum + " " + this.downSum);
    }
}
