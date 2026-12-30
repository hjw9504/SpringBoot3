package com.example.jdkproject.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PasskeyRegisterOptionsResponse {
    private String challenge;
    private Long timeout;
    private RelyingParty rp;
    private User user;

    @JsonProperty("pubKeyCredParams")
    private List<PubKeyCredParam> pubKeyCredParams;

    @JsonProperty("authenticatorSelection")
    private AuthenticatorSelection authenticatorSelection;

    private String attestation;

    @Getter
    @Builder
    public static class RelyingParty {
        private String id;
        private String name;
    }

    @Getter
    @Builder
    public static class User {
        private String id;
        private String name;

        @JsonProperty("displayName")
        private String displayName;
    }

    @Getter
    @Builder
    public static class PubKeyCredParam {
        private String type;
        private int alg;
    }

    @Getter
    @Builder
    public static class AuthenticatorSelection {
        @JsonProperty("residentKey")
        private String residentKey;

        @JsonProperty("userVerification")
        private String userVerification;
    }
}
