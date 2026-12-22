package com.echo.escalation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.echo.notification.EmailStatus;
import com.echo.notification.OutboxDispatcher;
import com.echo.notification.OutboxEmail;
import com.echo.notification.OutboxEmailRepository;
import com.echo.problem.Category;
import com.echo.problem.Problem;
import com.echo.problem.ProblemRepository;
import com.echo.problem.ProblemStatus;
import com.echo.user.Role;
import com.echo.user.User;
import com.echo.user.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Not @Transactional: these tests need several real transactions at once, so this class cleans up
 * after itself. The dev profile sets the threshold to 3 voices.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "h2"})
class EscalationIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ProblemRepository problems;
    @Autowired EscalationEventRepository events;
    @Autowired OutboxEmailRepository outbox;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired EscalationJob job;
    @Autowired EscalationService escalation;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcTemplate jdbc;

    private final List<User> people = new ArrayList<>();
    private UUID problemId;

    @BeforeEach
    void setUp() {
        outbox.deleteAll(); // leftovers from other test classes
        for (int i = 0; i < 8; i++) {
            people.add(users.save(new User("esc" + i + "@example.com", "Person " + i, "not-a-real-hash", Role.USER)));
        }
        problemId = problems.save(new Problem(people.getFirst(), "Factory dumping waste near campus",
                "Chemical waste is being dumped into the canal every night.",
                Category.ENVIRONMENT, "Escalation test", null, null)).getId();
    }

    @AfterEach
    void cleanUp() {
        problems.deleteById(problemId);
        users.deleteAll(people);
        outbox.deleteAll();
        jdbc.update("UPDATE authorities SET verified = TRUE");
    }

    @Test
    @DisplayName("Nothing is sent below the threshold; reaching it contacts level 1")
    void thresholdTriggersLevelOne() throws Exception {
        voice(0);
        voice(1);
        assertThat(problemStatus()).isEqualTo(ProblemStatus.OPEN);
        assertThat(outbox.count()).isZero();

        voice(2);
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_1);
        OutboxEmail email = latestEmail();
        assertThat(email.getRecipient()).isEqualTo("factory@example.com");
        assertThat(email.getSubject()).contains("3 people");
    }

    @Test
    @DisplayName("Eight simultaneous voices send exactly one email")
    void simultaneousVoicesEscalateOnce() throws Exception {
        List<Callable<Integer>> clicks = new ArrayList<>();
        for (User user : people) {
            clicks.add(() -> mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(user)))
                    .andReturn().getResponse().getStatus());
        }
        assertThat(atTheSameTime(clicks)).containsOnly(200);

        assertThat(problems.findVoiceCount(problemId)).isEqualTo(8);
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_1);
        assertThat(outbox.count()).isEqualTo(1);
        assertThat(events.findByProblemIdOrderByCreatedAt(problemId)).hasSize(1);
    }

    @Test
    @DisplayName("Silence climbs the ladder level by level, then closes the problem")
    void silenceClimbsTheLadder() throws Exception {
        reachLevelOne();
        String firstLink = latestToken();

        job.escalateOverdueProblems();
        assertThat(problemStatus()).as("deadline not reached yet").isEqualTo(ProblemStatus.LEVEL_1);

        missDeadline();
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_2);
        assertThat(latestEmail().getRecipient()).isEqualTo("municipal@example.com");
        reply(firstLink, "RESOLVE").andExpect(status().isNotFound()); // the factory's link has expired

        missDeadline();
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_3);
        assertThat(latestEmail().getRecipient()).isEqualTo("ngo@example.com");

        missDeadline();
        assertThat(problemStatus()).isEqualTo(ProblemStatus.CLOSED);
        assertThat(outbox.count()).isEqualTo(3);

        mvc.perform(get("/api/v1/problems/{id}/timeline", problemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].authorityName").value("Demo Factory Office"))
                .andExpect(jsonPath("$[3].to").value("CLOSED"));
        mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(people.get(5))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Two servers finding the same missed deadline move it only one level")
    void simultaneousSweepsMoveOnce() throws Exception {
        reachLevelOne();
        passDeadline();

        List<Callable<Boolean>> sweeps = List.of(
                () -> escalation.escalateOverdue(problemId), () -> escalation.escalateOverdue(problemId));
        assertThat(atTheSameTime(sweeps)).containsExactlyInAnyOrder(true, false);
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_2);
    }

    @Test
    @DisplayName("Acknowledging buys more time once; resolving finishes the problem")
    void acknowledgeThenResolve() throws Exception {
        reachLevelOne();
        String token = latestToken();
        mvc.perform(get("/api/v1/replies/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorityName").value("Demo Factory Office"));

        Instant before = problems.findById(problemId).orElseThrow().getRespondBy();
        reply(token, "ACKNOWLEDGE").andExpect(status().isNoContent());
        assertThat(problems.findById(problemId).orElseThrow().getRespondBy()).isAfter(before);
        reply(token, "ACKNOWLEDGE").andExpect(status().isConflict());

        reply(token, "RESOLVE").andExpect(status().isNoContent());
        assertThat(problemStatus()).isEqualTo(ProblemStatus.RESOLVED);
        reply(token, "RESOLVE").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Only the reporter can dispute a false 'resolved', and it goes to the next level")
    void disputeMovesUp() throws Exception {
        reachLevelOne();
        dispute(0).andExpect(status().isConflict()); // not resolved yet
        reply(latestToken(), "RESOLVE").andExpect(status().isNoContent());

        dispute(1).andExpect(status().isForbidden());
        dispute(0).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LEVEL_2"))
                .andExpect(jsonPath("$.currentAuthority").value("Demo Municipal Office"));
    }

    @Test
    @DisplayName("A level with no verified authority is skipped")
    void skipsUnverifiedAuthority() throws Exception {
        jdbc.update("UPDATE authorities SET verified = FALSE WHERE level = 'DIRECT'");
        reachLevelOne();
        assertThat(problemStatus()).isEqualTo(ProblemStatus.LEVEL_2);
    }

    @Test
    @DisplayName("Demo mode marks the email sent and shows it in the demo inbox")
    void dispatchesToDemoInbox() throws Exception {
        reachLevelOne();
        dispatcher.sendDueEmails();

        assertThat(latestEmail().getStatus()).isEqualTo(EmailStatus.SENT);
        mvc.perform(get("/api/v1/demo/inbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].to").value("factory@example.com"));
    }

    @Test
    @DisplayName("A failing mail server is retried later, and given up on after 5 attempts")
    void retriesThenGivesUp() throws Exception {
        reachLevelOne();
        OutboxDispatcher broken = new OutboxDispatcher(outbox, (to, subject, body) -> {
            throw new IllegalStateException("mail server down");
        }, transaction);

        broken.sendDueEmails();
        broken.sendDueEmails(); // not due again yet, so this does nothing
        assertThat(latestEmail().getAttempts()).isEqualTo(1);
        assertThat(latestEmail().getStatus()).isEqualTo(EmailStatus.PENDING);

        for (int i = 0; i < 6; i++) {
            jdbc.update("UPDATE outbox_emails SET next_attempt_at = created_at");
            broken.sendDueEmails();
        }
        assertThat(latestEmail().getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(latestEmail().getAttempts()).isEqualTo(5);
    }

    private void reachLevelOne() throws Exception {
        for (int i = 0; i < 3; i++) {
            voice(i);
        }
    }

    private void voice(int person) throws Exception {
        mvc.perform(put("/api/v1/problems/{id}/voice", problemId).with(as(people.get(person))))
                .andExpect(status().isOk());
    }

    private ResultActions reply(String token, String action) throws Exception {
        return mvc.perform(post("/api/v1/replies/{token}", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\": \"%s\", \"message\": \"We stopped the dumping\"}".formatted(action)));
    }

    private ResultActions dispute(int person) throws Exception {
        return mvc.perform(post("/api/v1/problems/{id}/dispute", problemId).with(as(people.get(person)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Still happening\"}"));
    }

    private void passDeadline() {
        jdbc.update("UPDATE problems SET respond_by = created_at WHERE id = ?", problemId);
    }

    private void missDeadline() {
        passDeadline();
        job.escalateOverdueProblems();
    }

    private ProblemStatus problemStatus() {
        return problems.findStatus(problemId).orElseThrow();
    }

    private OutboxEmail latestEmail() {
        return outbox.findTop20ByOrderByCreatedAtDesc().getFirst();
    }

    private String latestToken() {
        String body = latestEmail().getBody();
        return body.substring(body.indexOf('#') + 1).lines().findFirst().orElseThrow();
    }

    private static RequestPostProcessor as(User user) {
        return jwt().jwt(token -> token.subject(user.getId().toString()));
    }

    private static <T> List<T> atTheSameTime(List<Callable<T>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(20, TimeUnit.SECONDS));
            }
            return results;
        }
    }
}
