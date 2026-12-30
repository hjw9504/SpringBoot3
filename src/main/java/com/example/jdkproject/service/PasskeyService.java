package com.example.jdkproject.service;

import com.example.jdkproject.dto.PasskeyLoginOptionsResponse;
import com.example.jdkproject.dto.PasskeyRegisterOptionsResponse;
import com.example.jdkproject.dto.PasskeyRegisterVerifyRequest;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.entity.PasskeyCredentialVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.PasskeyCredentialRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@RequiredArgsConstructor
@Service
public class PasskeyService {

    private final RedisService redisService;
    private final MemberRepository memberRepository;
    private final PasskeyCredentialRepository passkeyCredentialRepository;
    private final ObjectMapper objectMapper;

    private static final String PASSKEY_CHALLENGE_KEY = "auth:passkey:challenge:";
    private static final String PASSKEY_REGISTER_KEY = "auth:passkey:register:";
    private static final long CHALLENGE_TTL = 5 * 60 * 1000L; // 5분
    private static final long PASSKEY_TIMEOUT = 60000L; // 60초

    @Value("${passkey.rp.id:localhost}")
    private String rpId;

    @Value("${passkey.rp.name:Auth Server}")
    private String rpName;

    @Value("${passkey.rp.origin:http://localhost:8081}")
    private String rpOrigin;

    // ===== Login Options =====

    public PasskeyLoginOptionsResponse generateLoginOptions(String userId) {
        String challenge = generateChallenge();

        List<PasskeyLoginOptionsResponse.AllowCredential> allowCredentials = null;
        String challengeOwner = "anonymous";

        if (userId != null) {
            MemberVo memberVo = memberRepository.findUserByUserId(userId);
            if (memberVo == null) {
                throw new CommonErrorException(ErrorStatus.NOT_FOUND);
            }

            challengeOwner = memberVo.getMemberId();

            List<PasskeyCredentialVo> credentials = passkeyCredentialRepository.findByMemberId(memberVo.getMemberId());
            if (!credentials.isEmpty()) {
                allowCredentials = credentials.stream()
                        .map(cred -> PasskeyLoginOptionsResponse.AllowCredential.builder()
                                .type("public-key")
                                .id(cred.getCredentialId())
                                .transports(cred.getTransports() != null
                                        ? Arrays.asList(cred.getTransports().split(","))
                                        : null)
                                .build())
                        .toList();
            }
        }

        String challengeKey = PASSKEY_CHALLENGE_KEY + challenge;
        redisService.saveToRedis(challengeKey, challengeOwner, CHALLENGE_TTL);

        return PasskeyLoginOptionsResponse.builder()
                .challenge(challenge)
                .timeout(PASSKEY_TIMEOUT)
                .rpId(rpId)
                .allowCredentials(allowCredentials)
                .userVerification("preferred")
                .build();
    }

    // ===== Register Options =====

    public PasskeyRegisterOptionsResponse generateRegisterOptions(String memberId) {
        MemberVo memberVo = memberRepository.findUserByMemberId(memberId)
                .filter(list -> !list.isEmpty())
                .map(List::getFirst)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

        String challenge = generateChallenge();

        // challenge를 Redis에 저장 (memberId 연결)
        String challengeKey = PASSKEY_REGISTER_KEY + challenge;
        redisService.saveToRedis(challengeKey, memberId, CHALLENGE_TTL);

        String userIdBase64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(memberId.getBytes());

        return PasskeyRegisterOptionsResponse.builder()
                .challenge(challenge)
                .timeout(PASSKEY_TIMEOUT)
                .rp(PasskeyRegisterOptionsResponse.RelyingParty.builder()
                        .id(rpId)
                        .name(rpName)
                        .build())
                .user(PasskeyRegisterOptionsResponse.User.builder()
                        .id(userIdBase64)
                        .name(memberVo.getUserId())
                        .displayName(memberVo.getNickname())
                        .build())
                .pubKeyCredParams(List.of(
                        PasskeyRegisterOptionsResponse.PubKeyCredParam.builder()
                                .type("public-key").alg(-7).build(),   // ES256
                        PasskeyRegisterOptionsResponse.PubKeyCredParam.builder()
                                .type("public-key").alg(-257).build()  // RS256
                ))
                .authenticatorSelection(PasskeyRegisterOptionsResponse.AuthenticatorSelection.builder()
                        .residentKey("preferred")
                        .userVerification("preferred")
                        .build())
                .attestation("none")
                .build();
    }

    // ===== Register Verify =====

    @Transactional
    @SuppressWarnings("unchecked")
    public void verifyRegistration(String memberId, PasskeyRegisterVerifyRequest request) {
        try {
            // 1. clientDataJSON 디코딩 및 검증
            byte[] clientDataBytes = Base64.getUrlDecoder().decode(request.getResponse().getClientDataJSON());
            Map<String, Object> clientData = objectMapper.readValue(clientDataBytes, Map.class);

            String type = (String) clientData.get("type");
            if (!"webauthn.create".equals(type)) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 2. challenge 검증
            String challenge = (String) clientData.get("challenge");
            String challengeKey = PASSKEY_REGISTER_KEY + challenge;
            Object storedOwner = redisService.getFromRedis(challengeKey);

            if (storedOwner == null || !memberId.equals(storedOwner.toString())) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_CHALLENGE_INVALID);
            }
            redisService.deleteFromRedis(challengeKey); // 일회성 challenge 삭제

            // 3. origin 검증 (설정된 origin과 정확히 일치)
            String origin = (String) clientData.get("origin");
            if (origin == null || !rpOrigin.equals(origin)) {
                log.warn("Origin mismatch - expected: {}, got: {}", rpOrigin, origin);
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 4. attestationObject 파싱 (CBOR)
            byte[] attestationBytes = Base64.getUrlDecoder().decode(request.getResponse().getAttestationObject());
            ObjectMapper cborMapper = new ObjectMapper(new CBORFactory());
            Map<String, Object> attestation = cborMapper.readValue(attestationBytes, Map.class);

            byte[] authData = (byte[]) attestation.get("authData");
            if (authData == null || authData.length < 37) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 5. rpIdHash 검증
            byte[] rpIdHash = Arrays.copyOfRange(authData, 0, 32);
            byte[] expectedRpIdHash = sha256(rpId);
            if (!MessageDigest.isEqual(rpIdHash, expectedRpIdHash)) {
                log.warn("rpIdHash mismatch");
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 6. flags 확인 (bit 0: UP, bit 6: AT)
            byte flags = authData[32];
            boolean userPresent = (flags & 0x01) != 0;
            boolean attestedCredentialData = (flags & 0x40) != 0;

            if (!userPresent || !attestedCredentialData) {
                log.warn("Invalid flags - UP: {}, AT: {}", userPresent, attestedCredentialData);
                throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
            }

            // 7. signCount 추출 (4 bytes, big-endian)
            long signCount = ByteBuffer.wrap(authData, 33, 4).getInt() & 0xFFFFFFFFL;

            // 8. attestedCredentialData 파싱
            // aaguid (16 bytes) + credentialIdLength (2 bytes) + credentialId + publicKey(COSE)
            int offset = 37;
            offset += 16; // skip aaguid

            int credentialIdLength = ByteBuffer.wrap(authData, offset, 2).getShort() & 0xFFFF;
            offset += 2;

            byte[] credentialIdBytes = Arrays.copyOfRange(authData, offset, offset + credentialIdLength);
            String credentialId = Base64.getUrlEncoder().withoutPadding().encodeToString(credentialIdBytes);
            offset += credentialIdLength;

            // 나머지가 COSE public key (CBOR)
            byte[] publicKeyBytes = Arrays.copyOfRange(authData, offset, authData.length);
            String publicKeyBase64 = Base64.getEncoder().encodeToString(publicKeyBytes);

            // 9. 중복 credential 체크
            if (passkeyCredentialRepository.findByCredentialId(credentialId).isPresent()) {
                throw new CommonErrorException(ErrorStatus.PASSKEY_ALREADY_REGISTERED);
            }

            // 10. DB 저장
            String transports = request.getTransports() != null
                    ? String.join(",", request.getTransports())
                    : null;

            PasskeyCredentialVo credential = PasskeyCredentialVo.builder()
                    .memberId(memberId)
                    .credentialId(credentialId)
                    .publicKey(publicKeyBase64)
                    .signCount(signCount)
                    .transports(transports)
                    .registerTime(LocalDateTime.now())
                    .build();

            passkeyCredentialRepository.save(credential);
            log.info("Passkey registered - memberId: {}, credentialId: {}", memberId, credentialId);

        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            log.error("Passkey registration verify error: ", e);
            throw new CommonErrorException(ErrorStatus.PASSKEY_VERIFICATION_FAIL);
        }
    }

    private String generateChallenge() {
        SecureRandom secureRandom = new SecureRandom();
        byte[] challengeBytes = new byte[32];
        secureRandom.nextBytes(challengeBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(challengeBytes);
    }

    private byte[] sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(input.getBytes());
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }
}
