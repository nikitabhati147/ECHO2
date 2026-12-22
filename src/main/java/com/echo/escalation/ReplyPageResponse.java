package com.echo.escalation;

import com.echo.problem.Problem;
import java.time.Instant;
import java.util.UUID;

/** What an authority sees after opening the link in its email. */
public record ReplyPageResponse(UUID problemId, String authorityName, String title, String description,
                                String locality, int voiceCount, Instant respondBy, boolean acknowledged) {

    static ReplyPageResponse from(Problem p) {
        return new ReplyPageResponse(p.getId(), p.getCurrentAuthority().getName(), p.getTitle(), p.getDescription(),
                p.getLocality(), p.getVoiceCount(), p.getRespondBy(), p.getAcknowledgedAt() != null);
    }
}
