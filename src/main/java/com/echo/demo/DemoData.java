package com.echo.demo;

import com.echo.notification.OutboxEmailRepository;
import com.echo.problem.Category;
import com.echo.problem.Problem;
import com.echo.problem.ProblemRepository;
import com.echo.problem.ProblemStatus;
import com.echo.user.Role;
import com.echo.user.User;
import com.echo.user.UserRepository;
import com.echo.voice.VoiceRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the public demo usable: there are always open sample problems one voice short of escalating,
 * and everything visitors create is deleted after a day.
 */
@Component
@Profile("demo")
public class DemoData {

    private static final Duration KEEP_FOR = Duration.ofDays(1);

    private record Sample(String title, String description, Category category, String locality) {
    }

    private static final List<Sample> SAMPLES = List.of(
            new Sample("Streetlights out on the hostel road",
                    "None of the lights between the hostel gate and the bus stop have worked for three weeks. "
                            + "Students walk back from the library in complete darkness.",
                    Category.SAFETY, "North Campus"),
            new Sample("Drain overflowing outside the primary school",
                    "The drain has been blocked since the last heavy rain. Children step through dirty water "
                            + "to reach the school gate every morning.",
                    Category.HEALTH, "Lake View"),
            new Sample("Factory dumping waste into the canal",
                    "A tanker empties dark, strong-smelling liquid into the canal behind the college most nights "
                            + "after 11 pm. Dead fish have started to appear near the footbridge.",
                    Category.ENVIRONMENT, "North Campus"));

    private final ProblemRepository problems;
    private final UserRepository users;
    private final VoiceRepository voices;
    private final OutboxEmailRepository outbox;

    public DemoData(ProblemRepository problems, UserRepository users, VoiceRepository voices,
                    OutboxEmailRepository outbox) {
        this.problems = problems;
        this.users = users;
        this.voices = voices;
        this.outbox = outbox;
    }

    /** Runs at startup, then every ten minutes. */
    @Scheduled(fixedDelayString = "PT10M")
    @Transactional
    public void refresh() {
        Instant cutoff = Instant.now().minus(KEEP_FOR);
        problems.deleteCreatedBefore(cutoff);
        outbox.deleteCreatedBefore(cutoff);

        List<UUID> neighbours = List.of(neighbour("neighbour1@echo.local", "Meera"),
                neighbour("neighbour2@echo.local", "Arjun"));
        for (Sample sample : SAMPLES) {
            if (!problems.existsByTitleAndStatus(sample.title(), ProblemStatus.OPEN)) {
                create(sample, neighbours);
            }
        }
    }

    private void create(Sample sample, List<UUID> neighbours) {
        User author = users.getReferenceById(neighbours.getFirst());
        UUID id = problems.saveAndFlush(new Problem(author, sample.title(), sample.description(),
                sample.category(), sample.locality(), null, null)).getId();
        for (UUID neighbour : neighbours) {
            voices.insertIfAbsent(UUID.randomUUID(), id, neighbour);
            problems.changeVoiceCount(id, 1);
        }
    }

    private UUID neighbour(String email, String name) {
        return users.findByEmail(email)
                // Not a valid BCrypt hash, so nobody can log in as a neighbour.
                .orElseGet(() -> users.saveAndFlush(new User(email, name, "login-disabled", Role.USER)))
                .getId();
    }
}
