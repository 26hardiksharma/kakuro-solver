package com.kakuro.api.dto;

import java.util.List;

public record SolveRequest(
        int rows,
        int cols,
        List<BlackCellInput> blackCells,
        List<PrefilledCellInput> prefilled,
        Long maxAttempts) {
}
