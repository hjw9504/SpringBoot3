package com.example.jdkproject.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class PasskeyRegisterVerifyRequest {
    private String id;

    @JsonProperty("rawId")
    private String rawId;

    private String type;
    private AuthenticatorResponse response;
    private List<String> transports;

    @Getter
    @Setter
    public static class AuthenticatorResponse {
        @JsonProperty("clientDataJSON")
        private String clientDataJSON;

        @JsonProperty("attestationObject")
        private String attestationObject;
    }
}
