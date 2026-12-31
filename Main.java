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

        Board board = new Board(5, 5);
        board.setBlackCell(0, 0, 0, 0);

        // Down clues
        for (int j = 1; j < 5; j++) {
            board.setBlackCell(0, j, 0, 10);
        }

        // Across clues
        for (int i = 1; i < 5; i++) {
            board.setBlackCell(i, 0, 10, 0);
        }

        board.display();

        CombinationGenerator generator = new CombinationGenerator();
        generator.initialize();

        System.out.println(CombinationGenerator.getCombinations(10, 3));

    }


    
}