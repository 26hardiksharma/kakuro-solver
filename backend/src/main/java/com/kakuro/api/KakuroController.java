package com.kakuro.api;

import com.kakuro.api.dto.GenerateRequest;
import com.kakuro.api.dto.GenerateResponse;
import com.kakuro.api.dto.SolveRequest;
import com.kakuro.api.dto.SolveResponse;
import com.kakuro.api.dto.UniqueCheckResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class KakuroController {
    private final KakuroService kakuroService;

    public KakuroController(KakuroService kakuroService) {
        this.kakuroService = kakuroService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @PostMapping("/solve")
    public SolveResponse solve(@RequestBody SolveRequest request) {
        return kakuroService.solve(request);
    }

    @PostMapping("/check-unique")
    public UniqueCheckResponse checkUnique(@RequestBody SolveRequest request) {
        return kakuroService.checkUnique(request);
    }

    @PostMapping("/generate")
    public GenerateResponse generate(@RequestBody(required = false) GenerateRequest request) {
        return kakuroService.generate(request);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class, IndexOutOfBoundsException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(RuntimeException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
