package com.example.jdkproject.dto;

import jakarta.validation.constraints.NotBlank;

public record BadIpRequest(
        @NotBlank String ip,
        String memo
) {
}
