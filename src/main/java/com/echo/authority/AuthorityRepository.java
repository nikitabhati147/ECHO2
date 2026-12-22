package com.echo.authority;

import com.echo.problem.Category;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuthorityRepository extends JpaRepository<Authority, UUID> {

    /** Verified authorities for this kind of problem, most specific first (exact place, then exact category). */
    @Query("""
            SELECT a FROM Authority a
            WHERE a.verified = TRUE
              AND a.level = :level
              AND (a.category IS NULL OR a.category = :category)
              AND (a.locality IS NULL OR LOWER(a.locality) = LOWER(:locality))
            ORDER BY CASE WHEN a.locality IS NULL THEN 1 ELSE 0 END,
                     CASE WHEN a.category IS NULL THEN 1 ELSE 0 END,
                     a.createdAt, a.id
            """)
    List<Authority> findBestMatches(AuthorityLevel level, Category category, String locality, Limit limit);
}
