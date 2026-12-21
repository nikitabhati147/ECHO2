package com.echo.common.web;

import java.util.List;
import org.springframework.data.domain.Page;

/** Stable JSON shape for paginated results (Spring's Page class isn't meant to be serialized as-is). */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages, boolean hasNext) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext());
    }
}
