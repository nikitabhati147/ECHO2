package com.echo.problem;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Full-stack tests: HTTP request -> controller -> service -> JPA -> real schema (Flyway) -> response.
 * Each test runs in a transaction that is rolled back, so tests never see each other's data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "h2"})
@Transactional
class ProblemApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    /** Skips token parsing and acts as the seeded demo user. Real tokens are covered in AuthApiIntegrationTest. */
    private static RequestPostProcessor demoUser() {
        return jwt().jwt(token -> token.subject("00000000-0000-0000-0000-000000000001"));
    }

    private static String problemJson(String title, String category, String locality) {
        return """
                {
                  "title": "%s",
                  "description": "Chemical waste is being dumped into the canal behind the college every night.",
                  "category": "%s",
                  "locality": "%s",
                  "latitude": 28.61,
                  "longitude": 77.20
                }
                """.formatted(title, category, locality);
    }

    @Test
    @DisplayName("POST creates a problem: 201, Location header, status OPEN, author from the token")
    void createsProblem() throws Exception {
        mvc.perform(post("/api/v1/problems").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(problemJson("Factory dumping waste near campus", "ENVIRONMENT", "Rohini")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/problems/")))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.voiceCount").value(0))
                .andExpect(jsonPath("$.author.displayName").value("Demo Student"));
    }

    @Test
    @DisplayName("POST with invalid fields returns 400 with a per-field error map")
    void rejectsInvalidProblem() throws Exception {
        mvc.perform(post("/api/v1/problems").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "short", "description": "too short", "locality": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.description").exists())
                .andExpect(jsonPath("$.errors.category").exists())
                .andExpect(jsonPath("$.errors.locality").exists());
    }

    @Test
    @DisplayName("POST with an unknown category value returns 400, not 500")
    void rejectsUnknownCategory() throws Exception {
        mvc.perform(post("/api/v1/problems").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(problemJson("Factory dumping waste near campus", "ALIENS", "Rohini")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET by id returns the problem; unknown id returns 404 problem detail")
    void getsProblemById() throws Exception {
        String location = mvc.perform(post("/api/v1/problems").with(demoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(problemJson("Broken streetlights on main road", "SAFETY", "Rohini")))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Broken streetlights on main road"));

        mvc.perform(get("/api/v1/problems/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not found"));
    }

    @Test
    @DisplayName("Feed filters by category and locality, newest first, paginated")
    void feedFiltersAndPaginates() throws Exception {
        for (String[] p : new String[][] {
                {"Factory dumping waste near campus", "ENVIRONMENT", "Rohini"},
                {"Garbage not collected for two weeks", "ENVIRONMENT", "Rohini"},
                {"Potholes on the college approach road", "INFRASTRUCTURE", "Rohini"},
                {"Smoke from brick kilns every evening", "ENVIRONMENT", "Dwarka"}}) {
            mvc.perform(post("/api/v1/problems").with(demoUser())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(problemJson(p[0], p[1], p[2])))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/api/v1/problems")
                        .param("category", "ENVIRONMENT")
                        .param("locality", "rohini")   // case-insensitive
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("Garbage not collected for two weeks"))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    @DisplayName("Feed rejects bad paging/filter params with 400")
    void feedRejectsBadParams() throws Exception {
        mvc.perform(get("/api/v1/problems").param("size", "500"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/problems").param("category", "ALIENS"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Health endpoint is up")
    void healthIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
