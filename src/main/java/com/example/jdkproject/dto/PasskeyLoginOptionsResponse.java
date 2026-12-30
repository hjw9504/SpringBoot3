package com.example.jdkproject.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PasskeyLoginOptionsResponse {
    private String challenge;
    private Long timeout;

    @JsonProperty("rpId")
    private String rpId;

    @JsonProperty("allowCredentials")
    private List<AllowCredential> allowCredentials;

    @JsonProperty("userVerification")
    private String userVerification;

    @Getter
    @Builder
    public static class AllowCredential {
        private String type;
        private String id;
        private List<String> transports;
    }
}