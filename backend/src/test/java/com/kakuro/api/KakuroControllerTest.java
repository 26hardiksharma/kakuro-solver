package com.kakuro.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class KakuroControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpointReturnsOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void solvesValidPuzzle() throws Exception {
        String payload = """
                {
                  "rows": 3,
                  "cols": 3,
                  "blackCells": [
                    {"row": 0, "col": 0, "acrossSum": 0, "downSum": 0},
                    {"row": 0, "col": 1, "acrossSum": 0, "downSum": 3},
                    {"row": 0, "col": 2, "acrossSum": 0, "downSum": 4},
                    {"row": 1, "col": 0, "acrossSum": 4, "downSum": 0},
                    {"row": 2, "col": 0, "acrossSum": 3, "downSum": 0}
                  ]
                }
                """;

        mockMvc.perform(post("/api/solve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.aborted").value(false))
                .andExpect(jsonPath("$.grid[1][1]").value(1))
                .andExpect(jsonPath("$.grid[1][2]").value(3))
                .andExpect(jsonPath("$.grid[2][1]").value(2))
                .andExpect(jsonPath("$.grid[2][2]").value(1));
    }

    @Test
    void checksUniqueness() throws Exception {
        String nonUnique = """
                {
                  "rows": 3,
                  "cols": 3,
                  "blackCells": [
                    {"row": 0, "col": 0, "acrossSum": 0, "downSum": 0},
                    {"row": 0, "col": 1, "acrossSum": 0, "downSum": 3},
                    {"row": 0, "col": 2, "acrossSum": 0, "downSum": 3},
                    {"row": 1, "col": 0, "acrossSum": 3, "downSum": 0},
                    {"row": 2, "col": 0, "acrossSum": 3, "downSum": 0}
                  ]
                }
                """;

        mockMvc.perform(post("/api/check-unique")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonUnique))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solutionsFound").value(2))
                .andExpect(jsonPath("$.unique").value(false));
    }

    @Test
    void rejectsInvalidGridSize() throws Exception {
        String payload = """
                {
                  "rows": 25,
                  "cols": 5,
                  "blackCells": [{"row": 0, "col": 0, "acrossSum": 0, "downSum": 0}]
                }
                """;

        mockMvc.perform(post("/api/solve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void generatesPuzzleAndRejectsInvalidDifficulty() throws Exception {
        mockMvc.perform(post("/api/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rows\": 5, \"cols\": 5, \"difficulty\": \"easy\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows").value(5))
                .andExpect(jsonPath("$.cols").value(5))
                .andExpect(jsonPath("$.difficulty").value("easy"))
                .andExpect(jsonPath("$.blackCells").isArray());

        mockMvc.perform(post("/api/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\": \"impossible\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
