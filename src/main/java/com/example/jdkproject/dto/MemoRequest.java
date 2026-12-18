package com.example.jdkproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MemoRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 255) String category,
        @NotBlank @Size(max = 255) String body
) {}
