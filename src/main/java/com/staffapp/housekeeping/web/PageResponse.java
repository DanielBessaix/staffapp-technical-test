package com.staffapp.housekeeping.web;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * A page of results with its position and totals. Spring's {@link Page} is not serialized directly: its JSON shape is
 * not stable and exposes internals.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages());
    }
}
