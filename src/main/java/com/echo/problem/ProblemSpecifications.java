package com.echo.problem;

import org.springframework.data.jpa.domain.Specification;

/** Composable WHERE-clause pieces for the feed. Each filter is optional. */
final class ProblemSpecifications {

    private ProblemSpecifications() {
    }

    static Specification<Problem> matching(ProblemFilter filter) {
        Specification<Problem> spec = (root, query, cb) -> cb.conjunction();
        if (filter.category() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), filter.category()));
        }
        if (filter.status() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), filter.status()));
        }
        if (filter.locality() != null && !filter.locality().isBlank()) {
            String locality = filter.locality().trim().toLowerCase();
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.get("locality")), locality));
        }
        return spec;
    }
}
