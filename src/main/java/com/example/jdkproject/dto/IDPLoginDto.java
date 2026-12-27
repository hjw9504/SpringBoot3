package com.example.jdkproject.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class IDPLoginDto {

    private String state;

    private String idpToken;
    private String idToken;
    private String idpType;

    private String name;
    private String email;
}
