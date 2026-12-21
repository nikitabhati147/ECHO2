package com.echo.problem;

/** Optional feed filters; a null field means "don't filter on this". */
public record ProblemFilter(Category category, ProblemStatus status, String locality) {
}
