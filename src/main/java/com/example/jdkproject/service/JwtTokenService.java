package com.example.jdkproject.service;

import com.example.jdkproject.domain.Member;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.TokenDto;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.entity.ServiceSecureVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.ServiceSecureRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.stereotype.Service;

import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@Service
public class JwtTokenService {

    private final ObjectMapper objectMapper;
    private final MemberRepository memberRepository;
    private final ServiceSecureRepository serviceSecureRepository;
    private final RedisService redisService;

    private static final String SERVICE_ID = "auth";
    private PublicKey cachedPublicKey;
    private PrivateKey cachedPrivateKey;
    private String cachedPublicKeyBase64;

    // 토큰 유효시간 60분
    private final long accessTokenTtl = 60 * 60 * 1000L;
    private final long refreshTokenTtl = 60 * 60 * 24 * 7 * 1000L;
    private final String ACCESS_TOKEN_KEY = "auth:at:";
    private static final String SESSION_GENERATION_KEY = "auth:generation:";
    private final String REFRESH_TOKEN_KEY = "auth:rt:";

    @PostConstruct
    public void initServiceKey() {
        try {
            ServiceSecureVo serviceSecureVo = serviceSecureRepository.findById(SERVICE_ID)
                    .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

            cachedPublicKeyBase64 = serviceSecureVo.getPublicKey();
            cachedPublicKey = getPublicKeyFromBase64Encrypted(serviceSecureVo.getPublicKey());
            cachedPrivateKey = getPrivateKeyFromBase64Encrypted(serviceSecureVo.getPrivateKey());
            log.info("Service RSA key loaded successfully.");
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize service key", e);
        }
    }

    public String getServicePublicKey() {
        return cachedPublicKeyBase64;
    }

    public PublicKey getServicePublicKeyObject() {
        return cachedPublicKey;
    }

    public PrivateKey getServicePrivateKey() {
        return cachedPrivateKey;
    }

    // JWT 토큰 생성
    public String createAccessToken(Member member, PrivateKey privateKey) {

        String jti = createJti();
        String key = ACCESS_TOKEN_KEY + member.getMemberId();

        Date now = new Date();

        String accessToken = Jwts.builder()
                .subject(member.getMemberId())
                .claim("jti", jti)
                .claim("iss", "jungs.com")
                .claim("role", member.getRole())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessTokenTtl))
                .signWith(privateKey, Jwts.SIG.RS512)
                .compact();

        redisService.saveToRedis(jti, member.getMemberId(), accessTokenTtl);
        redisService.saveListToRedis(key, accessToken, accessTokenTtl);

        return accessToken;
    }

    // 세대 값은 이후 발급된 토큰도 참조하므로 개별 토큰과 함께 만료시키지 않는다.
    public void revokeSessions(String memberId) {
        redisService.saveToRedis(SESSION_GENERATION_KEY + memberId, UUID.randomUUID().toString());
        redisService.deleteFromRedis(ACCESS_TOKEN_KEY + memberId);
    }

    private String refreshOwner(String memberId) {
        Object generation = redisService.getFromRedis(SESSION_GENERATION_KEY + memberId);
        return generation == null ? memberId : memberId + ":" + generation;
    }

    public String createRefreshToken(Member member) {
        return issueRefreshToken(refreshOwner(member.getMemberId()));
    }

    private String issueRefreshToken(String owner) {
        SecureRandom secureRandom = new SecureRandom();
        byte[] randomBytes = new byte[64]; // 64바이트 난수 생성
        secureRandom.nextBytes(randomBytes);

        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        String refreshTokenKey = REFRESH_TOKEN_KEY + refreshToken;

        redisService.saveToRedis(refreshTokenKey, owner, refreshTokenTtl);

        return refreshToken;
    }

    private TokenDto getNewAccessTokenAndRefreshToken(String memberId, String refreshTokenKey, String owner) {
        try {
            MemberVo memberVo = memberRepository.findUserByMemberId(memberId)
                    .filter(list -> !list.isEmpty())
                    .map(List::getFirst)
                    .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

            Member member = new Member().toMember(memberVo, memberVo.getUserId());

            String accessToken = createAccessToken(member, cachedPrivateKey);
            String refreshToken = issueRefreshToken(owner);

            redisService.deleteFromRedis(refreshTokenKey);
            // 발급 중 비밀번호가 재설정됐다면 새 토큰을 반환하지 않는다.
            if (!owner.equals(refreshOwner(memberId))) {
                redisService.deleteFromRedis(REFRESH_TOKEN_KEY + refreshToken);
                throw new CommonErrorException(ErrorStatus.REFRESH_TOKEN_VERIFY_FAIL);
            }

            return TokenDto.builder()
                    .accessToken(accessToken)
                    .refreshToken(refreshToken)
                    .memberId(memberId)
                    .build();
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            log.error("Get new access token & refresh token error : ", e);
            throw new CommonErrorException(ErrorStatus.TOKEN_PARSE_ERROR);
        }
    }

    public JtiInfo verifyToken(String token) {
        // token payload parse
        Map<String, String> claims = parsePayload(token);

        // get jti and info from redis
        String jti = claims.get("jti");
        String memberId = redisService.getFromRedis(jti).toString();
        String key = ACCESS_TOKEN_KEY + memberId;

        // token 조회 (최근 허용 토큰 체크)
        List<String> tokenList = redisService.getListFromRedis(key);
        if (tokenList.isEmpty() || !tokenList.contains(token)) {
            throw new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL);
        }

        validateAccessToken(token, cachedPublicKey);

        return JtiInfo.builder()
                .memberId(memberId)
                .role(claims.get("role"))
                .build();
    }

    // 토큰의 유효성 + 만료일자 확인
    public void validateAccessToken(String jwtToken, PublicKey publicKey) {
        Jws<Claims> claims = Jwts.parser()
                .verifyWith(publicKey)
                .build()
                .parseSignedClaims(jwtToken);

        if (claims.getPayload().getExpiration().before(new Date())) {
            throw new CommonErrorException(ErrorStatus.EXPIRED_TOKEN);
        }
    }

    public TokenDto validateRefreshToken(String refreshToken, String memberId) {
        String refreshTokenKey = REFRESH_TOKEN_KEY + refreshToken;
        String owner = refreshOwner(memberId);
        if (owner == null || !owner.equals(redisService.getFromRedis(refreshTokenKey))) {
            throw new CommonErrorException(ErrorStatus.REFRESH_TOKEN_VERIFY_FAIL);
        }

        return getNewAccessTokenAndRefreshToken(memberId, refreshTokenKey, owner);
    }

    public PublicKey getPublicKeyFromBase64Encrypted(String base64PublicKey) {
        try {
            byte[] decodedBase64PubKey = Base64.getDecoder().decode(base64PublicKey);

            return KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(decodedBase64PubKey));
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.TOKEN_PARSE_ERROR);
        }
    }

    public PrivateKey getPrivateKeyFromBase64Encrypted(String base64PrivateKey) {
        try {
            byte[] decodedBase64PrivateKey = Base64.getDecoder().decode(base64PrivateKey);

            return KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(decodedBase64PrivateKey));
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.TOKEN_PARSE_ERROR);
        }
    }

    private String createJti() {
        return RandomStringUtils.randomAlphanumeric(20);
    }

    private Map parsePayload(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) {
                throw new CommonErrorException(ErrorStatus.TOKEN_PARSE_ERROR);
            }

            // payload 부분 Base64 디코딩
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]));
            return objectMapper.readValue(payloadJson, Map.class);
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.TOKEN_PARSE_ERROR);
        }
    }
}
