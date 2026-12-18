package com.example.jdkproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MyCareerRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 100) String status,
        @Size(max = 255) String link,
        @Size(max = 500) String memo,
        @Size(max = 255) String endDate
) {}
