package com.kakuro.api.dto;

public record SolveResponse(
        boolean solved,
        boolean aborted,
        int[][] grid,
        long attempts,
        double elapsedMs,
        String message) {
}
