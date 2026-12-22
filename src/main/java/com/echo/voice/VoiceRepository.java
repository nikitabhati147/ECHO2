package com.echo.voice;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface VoiceRepository extends JpaRepository<Voice, UUID> {

    /**
     * Adds a voice unless this user already has one on this problem.
     * The unique constraint decides, in a single statement, so simultaneous clicks can't both win.
     *
     * @return 1 if a voice was added, 0 if it already existed
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO voices (id, problem_id, user_id, created_at)
            VALUES (:id, :problemId, :userId, CURRENT_TIMESTAMP)
            ON CONFLICT DO NOTHING
            """)
    int insertIfAbsent(UUID id, UUID problemId, UUID userId);

    @Query("SELECT v.problem.id FROM Voice v WHERE v.user.id = :userId AND v.problem.id IN :problemIds")
    List<UUID> findVoicedProblemIds(UUID userId, List<UUID> problemIds);

    /** @return 1 if a voice was removed, 0 if there was none */
    @Modifying
    @Query("DELETE FROM Voice v WHERE v.problem.id = :problemId AND v.user.id = :userId")
    int deleteVoice(UUID problemId, UUID userId);
}
