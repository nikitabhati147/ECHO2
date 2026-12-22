package com.echo.voice;

import com.echo.common.web.NotFoundException;
import com.echo.problem.ProblemRepository;
import com.echo.user.CurrentUserProvider;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds and removes voices. The voice row and the problem's voice_count change in one transaction,
 * and the count moves only if a row really was added or removed, so the two always agree.
 */
@Service
public class VoiceService {

    private final VoiceRepository voices;
    private final ProblemRepository problems;
    private final CurrentUserProvider currentUser;

    public VoiceService(VoiceRepository voices, ProblemRepository problems, CurrentUserProvider currentUser) {
        this.voices = voices;
        this.problems = problems;
        this.currentUser = currentUser;
    }

    @Transactional
    public VoiceResponse add(UUID problemId) {
        UUID userId = currentUser.requireCurrentUser().getId();
        requireProblem(problemId);
        if (voices.insertIfAbsent(UUID.randomUUID(), problemId, userId) == 1) {
            problems.changeVoiceCount(problemId, 1);
        }
        return new VoiceResponse(problemId, true, problems.findVoiceCount(problemId));
    }

    @Transactional
    public VoiceResponse remove(UUID problemId) {
        UUID userId = currentUser.requireCurrentUser().getId();
        requireProblem(problemId);
        if (voices.deleteVoice(problemId, userId) == 1) {
            problems.changeVoiceCount(problemId, -1);
        }
        return new VoiceResponse(problemId, false, problems.findVoiceCount(problemId));
    }

    private void requireProblem(UUID problemId) {
        if (!problems.existsById(problemId)) {
            throw new NotFoundException("Problem", problemId);
        }
    }
}
