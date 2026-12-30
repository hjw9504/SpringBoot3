package com.example.jdkproject.service;

import com.example.jdkproject.domain.Member;
import com.example.jdkproject.dto.PasskeyResponse;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.entity.PasskeyCredentialVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.PasskeyCredentialRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;
import com.yubico.webauthn.exception.AssertionFailedException;
import com.yubico.webauthn.exception.RegistrationFailedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@Service
public class PasskeyService {

    private final RelyingParty relyingParty;
    private final JwtTokenService jwtTokenService;
    private final RedisService redisService;
    private final MemberRepository memberRepository;
    private final PasskeyCredentialRepository passkeyCredentialRepository;
    private final ObjectMapper objectMapper;

    private static final String PASSKEY_REGISTER_KEY = "auth:passkey:register:";
    private static final String PASSKEY_LOGIN_KEY = "auth:passkey:login:";
    private static final long CHALLENGE_TTL = 5 * 60 * 1000L; // 5분

    // ===== Passkey 목록 조회 =====

    public List<PasskeyResponse> getPasskeys(String memberId) {
        return passkeyCredentialRepository.findByMemberId(memberId).stream()
                .map(PasskeyResponse::from)
                .toList();
    }

    // ===== Passkey 삭제 =====

    @Transactional
    public void deletePasskey(String memberId, Long passkeyId) {
        PasskeyCredentialVo credential = passkeyCredentialRepository.findByIdAndMemberId(passkeyId, memberId)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

        passkeyCredentialRepository.delete(credential);
        log.info("Passkey deleted - memberId: {}, passkeyId: {}", memberId, passkeyId);
    }

    // ===== Register Options =====

    public JsonNode generateRegisterOptions(String memberId) {
        try {
            MemberVo memberVo = memberRepository.findUserByMemberId(memberId)
                    .filter(list -> !list.isEmpty())
                    .map(List::getFirst)
                    .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

            PublicKeyCredentialCreationOptions options = relyingParty.startRegistration(
                    StartRegistrationOptions.builder()
                            .user(UserIdentity.builder()
                                    .name(memberVo.getUserId())
                                    .displayName(memberVo.getNickname() != null ? memberVo.getNickname() : memberVo.getUserId())
                                    .id(new ByteArray(memberId.getBytes(StandardCharsets.UTF_8)))
                                    .build())
                            .build());

            // Redis에 options JSON 저장 (verify에서 사용)
            String optionsJson = options.toJson();
            redisService.saveToRedis(PASSKEY_REGISTER_KEY + memberId, optionsJson, CHALLENGE_TTL);

            return objectMapper.readTree(optionsJson);
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to generate register options: ", e);
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    // ===== Register Verify =====

    @Transactional
    public void verifyRegistration(String memberId, String requestBody) {
        try {
            // 1. Redis에서 저장된 options 조회
            String optionsJson = (String) redisService.getFromRedis(PASSKEY_REGISTER_KEY + memberId);
            if (optionsJson == null) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_CHALLENGE_INVALID);
            }

            PublicKeyCredentialCreationOptions options =
                    PublicKeyCredentialCreationOptions.fromJson(optionsJson);

            // 2. 클라이언트 응답 파싱
            PublicKeyCredential<AuthenticatorAttestationResponse, ClientRegistrationExtensionOutputs> pkc =
                    PublicKeyCredential.parseRegistrationResponseJson(requestBody);

            // 3. Yubico 라이브러리가 모든 검증 수행 (challenge, origin, rpIdHash, flags, attestation)
            RegistrationResult result = relyingParty.finishRegistration(
                    FinishRegistrationOptions.builder()
                            .request(options)
                            .response(pkc)
                            .build());

            // 4. challenge 일회성 삭제
            redisService.deleteFromRedis(PASSKEY_REGISTER_KEY + memberId);

            // 5. 중복 credential 체크
            String credentialId = result.getKeyId().getId().getBase64Url();
            if (passkeyCredentialRepository.findByCredentialId(credentialId).isPresent()) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_ALREADY_REGISTERED);
            }

            // 6. transports 추출
            var transportSet = pkc.getResponse().getTransports();
            String transports = transportSet.isEmpty() ? null
                    : transportSet.stream()
                            .map(AuthenticatorTransport::getId)
                            .collect(Collectors.joining(","));

            // 7. DB 저장
            PasskeyCredentialVo credential = PasskeyCredentialVo.builder()
                    .memberId(memberId)
                    .credentialId(credentialId)
                    .publicKey(result.getPublicKeyCose().getBase64())
                    .signCount(result.getSignatureCount())
                    .transports(transports)
                    .registerTime(LocalDateTime.now())
                    .build();

            passkeyCredentialRepository.save(credential);
            log.info("Passkey registered - memberId: {}, credentialId: {}", memberId, credentialId);

        } catch (CommonErrorException e) {
            throw e;
        } catch (RegistrationFailedException e) {
            log.warn("Passkey registration verification failed: {}", e.getMessage());
            throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
        } catch (Exception e) {
            log.error("Passkey registration verify error: ", e);
            throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
        }
    }

    // ===== Login Verify =====

    @Transactional
    public Member verifyLogin(String requestBody) {
        try {
            // 1. 클라이언트 응답 파싱
            PublicKeyCredential<AuthenticatorAssertionResponse, ClientAssertionExtensionOutputs> pkc =
                    PublicKeyCredential.parseAssertionResponseJson(requestBody);

            // 2. challenge로 Redis에서 저장된 assertion request 조회
            String challenge = pkc.getResponse().getClientData().getChallenge().getBase64Url();
            String requestJson = (String) redisService.getFromRedis(PASSKEY_LOGIN_KEY + challenge);
            if (requestJson == null) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_CHALLENGE_INVALID);
            }

            AssertionRequest assertionRequest = AssertionRequest.fromJson(requestJson);

            // 3. Yubico 라이브러리가 모든 검증 수행 (challenge, origin, rpIdHash, signature, signCount)
            AssertionResult result = relyingParty.finishAssertion(
                    FinishAssertionOptions.builder()
                            .request(assertionRequest)
                            .response(pkc)
                            .build());

            if (!result.isSuccess()) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 4. challenge 일회성 삭제
            redisService.deleteFromRedis(PASSKEY_LOGIN_KEY + challenge);

            // 5. signCount 업데이트
            RegisteredCredential credential = result.getCredential();
            String credentialId = credential.getCredentialId().getBase64Url();
            passkeyCredentialRepository.findByCredentialId(credentialId)
                    .ifPresent(cred -> {
                        cred.updateSignCount(result.getSignatureCount());
                        passkeyCredentialRepository.save(cred);
                    });

            // 6. 멤버 조회 및 JWT 토큰 발급
            String memberId = new String(credential.getUserHandle().getBytes(), StandardCharsets.UTF_8);
            MemberVo memberVo = memberRepository.findUserByMemberId(memberId)
                    .filter(list -> !list.isEmpty())
                    .map(List::getFirst)
                    .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

            Member member = new Member().toMember(memberVo, memberVo.getUserId());

            String accessToken = jwtTokenService.createAccessToken(member, jwtTokenService.getServicePrivateKey());
            member.setAccessToken(accessToken);

            String refreshToken = jwtTokenService.createRefreshToken(member);
            member.setRefreshToken(refreshToken);

            memberVo.updateMemberLastLoginTime();
            memberRepository.save(memberVo);

            log.info("Passkey login success - memberId: {}", memberId);
            return member;

        } catch (CommonErrorException e) {
            throw e;
        } catch (AssertionFailedException e) {
            log.warn("Passkey login verification failed: {}", e.getMessage());
            throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
        } catch (Exception e) {
            log.error("Passkey login verify error: ", e);
            throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
        }
    }

    // ===== Login Options =====

    public JsonNode generateLoginOptions(String userId) {
        try {
            var assertionRequestBuilder = StartAssertionOptions.builder();

            if (userId != null) {
                MemberVo memberVo = memberRepository.findUserByUserId(userId);
                if (memberVo == null) {
                    throw new CommonErrorException(ErrorStatus.NOT_FOUND);
                }
                assertionRequestBuilder.username(userId);
            }

            AssertionRequest assertionRequest = relyingParty.startAssertion(assertionRequestBuilder.build());

            // Redis에 assertion request 저장 (login verify에서 사용)
            String requestJson = assertionRequest.toJson();
            String challengeKey = assertionRequest.getPublicKeyCredentialRequestOptions()
                    .getChallenge().getBase64Url();
            redisService.saveToRedis(PASSKEY_LOGIN_KEY + challengeKey, requestJson, CHALLENGE_TTL);

            return objectMapper.readTree(
                    assertionRequest.getPublicKeyCredentialRequestOptions().toCredentialsGetJson());
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to generate login options: ", e);
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }
}
