package com.example.jdkproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MyProfileRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 255) String status,
        @Size(max = 255) String type,
        String body
) {}
