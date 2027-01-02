package com.example.jdkproject.service.thirdparty;

import com.example.jdkproject.client.GithubAuthClient;
import com.example.jdkproject.client.GithubOidcClient;
import com.example.jdkproject.client.NaverAuthClient;
import com.example.jdkproject.client.NaverOidcClient;
import com.example.jdkproject.domain.thirdparty.OAuth2Request;
import com.example.jdkproject.domain.thirdparty.OAuth2Response;
import com.example.jdkproject.entity.OAuthVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.service.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Slf4j
@RequiredArgsConstructor
@Service
public class GithubService implements ThirdService {

    private final GithubAuthClient githubAuthClient;
    private final GithubOidcClient githubOidcClient;
    private final RedisService redisService;

    @Value("${oauth.base.url}")
    private String BASE_URL;

    @Override
    public String getOAuthType() {
        return "github";
    }

    private static final long CODE_VERIFIER_TTL = 600000L; // 10분

    @Override
    public String getOAuthUrl(OAuthVo oAuthVo, String state) {
        String codeVerifier = generateCodeVerifier();
        redisService.saveToRedis(state, codeVerifier, CODE_VERIFIER_TTL);

        return UriComponentsBuilder.fromHttpUrl("https://github.com/login/oauth/authorize")
                .queryParam("client_id", oAuthVo.getClientId())
                .queryParam("redirect_uri", BASE_URL + "/oauth/callback/" + oAuthVo.getIdpType())
                .queryParam("state", state)
                .queryParam("code_challenge", generateCodeChallenge(codeVerifier))
                .queryParam("code_challenge_method", "S256")
                .build()
                .toUriString();
    }

    @Override
    public String getOAuthResponse(OAuthVo oAuthVo, String code, String state) {
        String codeVerifier = (String) redisService.getFromRedis(state);
        redisService.deleteFromRedis(state);

        OAuth2Request request = OAuth2Request.builder()
                .client_id(oAuthVo.getClientId())
                .client_secret(oAuthVo.getClientSecret())
                .code(code)
                .redirect_uri(BASE_URL + "/oauth/callback/" + oAuthVo.getIdpType())
                .code_verifier(codeVerifier)
                .build();

        return githubAuthClient.getIdToken(request).getAccess_token();
    }

    private String generateCodeVerifier() {
        SecureRandom secureRandom = new SecureRandom();
        byte[] codeVerifier = new byte[32];
        secureRandom.nextBytes(codeVerifier);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(codeVerifier);
    }

    private String generateCodeChallenge(String codeVerifier) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate code challenge", e);
        }
    }

    @Override
    public String verifyIDPToken(String token) {
        try {
            return githubOidcClient.verifyIdToken("Bearer "+token).getResponse().getId();
        } catch (Exception e) {
            log.warn("Error verifying idp access token : {}", token);
            throw new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL);
        }
    }

}
