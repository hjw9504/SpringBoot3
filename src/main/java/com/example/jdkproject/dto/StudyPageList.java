package com.example.jdkproject.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record StudyPageList(
        List<StudyPageSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext,
        boolean hasPrevious
) {
    public static StudyPageList from(Page<StudyPageSummary> result) {
        return new StudyPageList(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast(),
                result.hasNext(), result.hasPrevious());
    }
}
