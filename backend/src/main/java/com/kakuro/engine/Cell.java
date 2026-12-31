package com.kakuro.engine;

public class Cell {
    static final int ALL_DIGITS_MASK = 0b1111111110; // Bits 1..9

    public boolean isBlack = false;
    public int value = 0;
    public int acrossSum = 0;
    public int downSum = 0;

    public Run horizontalRun;
    public Run verticalRun;

    public Cell() {
    }

    public Cell(boolean isBlack, int value, int acrossSum, int downSum) {
        this.isBlack = isBlack;
        this.value = value;
        this.acrossSum = acrossSum;
        this.downSum = downSum;
    }

    public void display() {
        System.out.println(this.isBlack + " " + this.value + " " + this.acrossSum + " " + this.downSum);
    }
}
