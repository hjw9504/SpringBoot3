package com.example.jdkproject.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StudyPageRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 255) String title,
        @NotNull JsonNode content,
        String summary,
        JsonNode tags,
        boolean isPublished
) {
    public StudyPageRequest {
        if (content != null && content.isNull()) content = null;
        if (tags != null && tags.isNull()) tags = null;
    }
}
