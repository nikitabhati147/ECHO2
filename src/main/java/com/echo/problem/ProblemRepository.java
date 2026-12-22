package com.echo.problem;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProblemRepository extends JpaRepository<Problem, UUID>, JpaSpecificationExecutor<Problem> {

    /*
     * @EntityGraph loads each problem's author in the SAME query (a join).
     * Without it, a page of 20 problems would run 1 query for the page + 20 more for the authors:
     * the classic "N+1 query" problem.
     */
    @Override
    @EntityGraph(attributePaths = "author")
    Page<Problem> findAll(Specification<Problem> spec, Pageable pageable);

    @EntityGraph(attributePaths = "author")
    Optional<Problem> findWithAuthorById(UUID id);

    /*
     * The database does the arithmetic. Reading the count in Java, adding 1 and saving it back
     * would lose voices whenever two people click at the same moment.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Problem p SET p.voiceCount = p.voiceCount + :delta WHERE p.id = :id")
    void changeVoiceCount(UUID id, int delta);

    @Query("SELECT p.voiceCount FROM Problem p WHERE p.id = :id")
    int findVoiceCount(UUID id);
}
