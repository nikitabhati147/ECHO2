package com.echo.problem;

import com.echo.common.web.NotFoundException;
import com.echo.user.CurrentUserProvider;
import com.echo.user.User;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProblemService {

    private static final Logger log = LoggerFactory.getLogger(ProblemService.class);
    // "id" is a tie-breaker: without a unique sort key, rows with equal timestamps can repeat or vanish across pages.
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ProblemRepository problems;
    private final CurrentUserProvider currentUser;

    public ProblemService(ProblemRepository problems, CurrentUserProvider currentUser) {
        this.problems = problems;
        this.currentUser = currentUser;
    }

    @Transactional
    public ProblemResponse create(CreateProblemRequest request) {
        User author = currentUser.requireCurrentUser();
        Problem problem = new Problem(
                author,
                request.title().trim(),
                request.description().trim(),
                request.category(),
                request.locality().trim(),
                request.latitude(),
                request.longitude());
        Problem saved = problems.saveAndFlush(problem);
        log.info("Problem created id={} category={} locality={}", saved.getId(), saved.getCategory(), saved.getLocality());
        return ProblemResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ProblemResponse get(UUID id) {
        return problems.findWithAuthorById(id)
                .map(ProblemResponse::from)
                .orElseThrow(() -> new NotFoundException("Problem", id));
    }

    @Transactional(readOnly = true)
    public Page<ProblemResponse> feed(ProblemFilter filter, int page, int size) {
        return problems.findAll(ProblemSpecifications.matching(filter), PageRequest.of(page, size, NEWEST_FIRST))
                .map(ProblemResponse::from);
    }
}
