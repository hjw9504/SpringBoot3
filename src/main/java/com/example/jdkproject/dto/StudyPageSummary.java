package com.example.jdkproject.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;

public record StudyPageSummary(
        Long pageId,
        Long categoryId,
        String title,
        String summary,
        JsonNode tags,
        long viewCount,
        @JsonProperty("isPublished") boolean published,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}