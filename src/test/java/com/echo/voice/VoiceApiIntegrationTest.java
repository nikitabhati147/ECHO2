package com.echo.voice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.echo.problem.Category;
import com.echo.problem.Problem;
import com.echo.problem.ProblemRepository;
import com.echo.user.Role;
import com.echo.user.User;
import com.echo.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Not @Transactional, unlike the other tests: the concurrency tests need several real transactions
 * that see each other's committed data. So this class cleans up after itself.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "h2"})
class VoiceApiIntegrationTest {

    private static final int CLICKS = 8;

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    ProblemRepository problems;

    @Autowired
    VoiceRepository voices;

    private final List<User> people = new ArrayList<>();
    private UUID problemId;

    @BeforeEach
    void setUp() {
        for (int i = 0; i < CLICKS; i++) {
            people.add(users.save(new User("voter" + i + "@example.com", "Voter " + i, "not-a-real-hash", Role.USER)));
        }
        problemId = problems.save(new Problem(people.getFirst(), "Open drain next to the school gate",
                "The drain has been uncovered for a month and children walk past it.",
                Category.SAFETY, "Voice test", null, null)).getId();
    }

    @AfterEach
    void cleanUp() {
        problems.deleteById(problemId); // its voices go too (ON DELETE CASCADE)
        users.deleteAll(people);
    }

    private static RequestPostProcessor as(User user) {
        return jwt().jwt(token -> token.subject(user.getId().toString()));
    }

    @Test
    @DisplayName("Voicing twice counts once; removing twice is also harmless")
    void voiceIsIdempotent() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(people.get(0))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.voiced").value(true))
                    .andExpect(jsonPath("$.voiceCount").value(1));
        }
        mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(people.get(1))))
                .andExpect(jsonPath("$.voiceCount").value(2));
        mvc.perform(get("/api/v1/problems/{id}", problemId))
                .andExpect(jsonPath("$.voiceCount").value(2));
        mvc.perform(get("/api/v1/voices/mine").param("problemIds", problemId.toString()).with(as(people.get(0))))
                .andExpect(jsonPath("$[0]").value(problemId.toString()));
        mvc.perform(get("/api/v1/voices/mine").param("problemIds", problemId.toString()).with(as(people.get(3))))
                .andExpect(jsonPath("$").isEmpty());
        for (int i = 0; i < 2; i++) {
            mvc.perform(delete("/api/v1/problems/{id}/voice", problemId).with(as(people.get(0))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.voiced").value(false))
                    .andExpect(jsonPath("$.voiceCount").value(1));
        }
    }

    @Test
    @DisplayName("Needs a login (401) and an existing problem (404)")
    void rejectsAnonymousAndUnknownProblem() throws Exception {
        mvc.perform(put("/api/v1/problems/{id}/voice", problemId)).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/problems/{id}/voice", UUID.randomUUID()).with(as(people.get(0))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("One user clicking many times at once is counted once")
    void simultaneousClicksFromOneUser() throws Exception {
        List<User> sameUser = new ArrayList<>();
        for (int i = 0; i < CLICKS; i++) {
            sameUser.add(people.getFirst());
        }
        assertThat(voiceAtTheSameTime(sameUser)).containsOnly(200);
        assertCount(1);
    }

    @Test
    @DisplayName("Many users clicking at once are all counted")
    void simultaneousClicksFromManyUsers() throws Exception {
        assertThat(voiceAtTheSameTime(people)).containsOnly(200);
        assertCount(CLICKS);
    }

    @Test
    @DisplayName("Saving a problem that was loaded earlier doesn't erase newer voices")
    void staleSaveKeepsVoices() throws Exception {
        Problem loadedEarlier = problems.findById(problemId).orElseThrow();
        mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(people.get(0))))
                .andExpect(status().isOk());

        ReflectionTestUtils.setField(loadedEarlier, "title", "Open drain near school");
        problems.save(loadedEarlier);

        assertThat(problems.findById(problemId).orElseThrow().getTitle()).isEqualTo("Open drain near school");
        assertCount(1);
    }

    private void assertCount(int expected) {
        assertThat(problems.findVoiceCount(problemId)).isEqualTo(expected);
        assertThat(voices.count()).isEqualTo(expected);
    }

    private List<Integer> voiceAtTheSameTime(List<User> clickers) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(clickers.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (User user : clickers) {
                results.add(pool.submit(() -> {
                    start.await();
                    return mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(user)))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get(20, TimeUnit.SECONDS));
            }
            return statuses;
        }
    }
}
