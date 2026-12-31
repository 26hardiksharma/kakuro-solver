

        if (solver.solve()) {
            System.out.println("Solution:");
            board.display();
        } else {
            System.out.println("No solution exists.");
        }