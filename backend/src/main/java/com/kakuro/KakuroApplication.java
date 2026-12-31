package com.kakuro;

import com.kakuro.engine.CombinationGenerator;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KakuroApplication {
    public static void main(String[] args) {
        CombinationGenerator.initialize();
        SpringApplication.run(KakuroApplication.class, args);
    }
}
