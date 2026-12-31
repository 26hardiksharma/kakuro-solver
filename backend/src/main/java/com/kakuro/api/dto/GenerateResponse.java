package com.kakuro.api.dto;

import java.util.List;

public record GenerateResponse(
        int rows,
        int cols,
        String difficulty,
        boolean unique,
        List<BlackCellInput> blackCells,
        double elapsedMs) {
}
