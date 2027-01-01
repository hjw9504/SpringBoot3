package com.example.jdkproject.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class AuthEmailDto {
    private String userId;
    private String email;
    private String emailVerifyToken;
    private String authCode;
}
