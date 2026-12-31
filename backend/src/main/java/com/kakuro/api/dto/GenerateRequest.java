package com.kakuro.api.dto;

public record GenerateRequest(Integer rows, Integer cols, String difficulty) {
}
