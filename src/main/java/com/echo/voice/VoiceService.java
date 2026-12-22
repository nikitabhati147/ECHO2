package com.echo.voice;

import com.echo.common.web.ConflictException;
import com.echo.common.web.NotFoundException;
import com.echo.escalation.EscalationService;
import com.echo.problem.ProblemRepository;
import com.echo.problem.ProblemStatus;
import com.echo.user.CurrentUserProvider;
import java.util.List;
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
    private final EscalationService escalation;

    public VoiceService(VoiceRepository voices, ProblemRepository problems, CurrentUserProvider currentUser,
                        EscalationService escalation) {
        this.voices = voices;
        this.problems = problems;
        this.currentUser = currentUser;
        this.escalation = escalation;
    }

    @Transactional
    public VoiceResponse add(UUID problemId) {
        UUID userId = currentUser.requireCurrentUser().getId();
        requireActiveProblem(problemId);
        if (voices.insertIfAbsent(UUID.randomUUID(), problemId, userId) == 1) {
            problems.changeVoiceCount(problemId, 1);
            // Enough voices? Then the first authority is contacted in this same transaction.
            escalation.onVoiceAdded(problems.findById(problemId).orElseThrow());
        }
        return new VoiceResponse(problemId, true, problems.findVoiceCount(problemId));
    }

    @Transactional
    public VoiceResponse remove(UUID problemId) {
        UUID userId = currentUser.requireCurrentUser().getId();
        requireActiveProblem(problemId);
        if (voices.deleteVoice(problemId, userId) == 1) {
            problems.changeVoiceCount(problemId, -1);
        }
        return new VoiceResponse(problemId, false, problems.findVoiceCount(problemId));
    }

    /** Which of these problems has the current user voiced? One query for a whole page of the feed. */
    @Transactional(readOnly = true)
    public List<UUID> voicedByMe(List<UUID> problemIds) {
        return voices.findVoicedProblemIds(currentUser.requireCurrentUser().getId(), problemIds);
    }

    private void requireActiveProblem(UUID problemId) {
        ProblemStatus status = problems.findStatus(problemId)
                .orElseThrow(() -> new NotFoundException("Problem", problemId));
        if (status.isFinished()) {
            throw new ConflictException("This problem is finished, so its voices can't change");
        }
    }
}
