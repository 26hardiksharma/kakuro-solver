package com.kakuro.api.dto;

public record UniqueCheckResponse(
        int solutionsFound,
        boolean unique,
        long attempts,
        double elapsedMs) {
}
