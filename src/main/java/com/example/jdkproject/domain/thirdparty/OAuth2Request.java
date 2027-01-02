package com.example.jdkproject.domain.thirdparty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OAuth2Request {
    String grant_type;
    String client_id;
    String client_secret;
    String redirect_uri;
    String code;
    String state;
    String code_verifier;
    String code_challenge;
    String code_challenge_method;
    String refresh_token;
}
