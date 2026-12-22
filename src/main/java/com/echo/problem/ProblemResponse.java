package com.echo.problem;

import java.time.Instant;
import java.util.UUID;

/**
 * What the API returns. Entities are never serialized directly: this keeps the API contract stable
 * when the database changes, and stops internal fields (password hashes, versions) from leaking.
 */
public record ProblemResponse(
        UUID id,
        String title,
        String description,
        Category category,
        ProblemStatus status,
        String locality,
        Double latitude,
        Double longitude,
        int voiceCount,
        Author author,
        String currentAuthority,
        Instant respondBy,
        boolean acknowledged,
        Instant createdAt,
        Instant updatedAt) {

    public record Author(UUID id, String displayName) {
    }

    public static ProblemResponse from(Problem p) {
        return new ProblemResponse(
                p.getId(),
                p.getTitle(),
                p.getDescription(),
                p.getCategory(),
                p.getStatus(),
                p.getLocality(),
                p.getLatitude(),
                p.getLongitude(),
                p.getVoiceCount(),
                new Author(p.getAuthor().getId(), p.getAuthor().getDisplayName()),
                p.getCurrentAuthority() == null ? null : p.getCurrentAuthority().getName(),
                p.getRespondBy(),
                p.getAcknowledgedAt() != null,
                p.getCreatedAt(),
                p.getUpdatedAt());
    }
}
