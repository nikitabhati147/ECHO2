package com.echo.escalation;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EscalationEventRepository extends JpaRepository<EscalationEvent, UUID> {

    @EntityGraph(attributePaths = "authority")
    List<EscalationEvent> findByProblemIdOrderByCreatedAt(UUID problemId);
}
