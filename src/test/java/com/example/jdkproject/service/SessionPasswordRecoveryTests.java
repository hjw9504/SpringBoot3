package com.example.jdkproject.service;

import com.example.jdkproject.domain.Member;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.entity.ServiceSecureVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.ServiceSecureRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.KeyPairGenerator;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionPasswordRecoveryTests {
    private final Map<String, String> values = new HashMap<>();
    private final Map<String, List<String>> lists = new HashMap<>();
    private final RedisService redis = mock(RedisService.class);
    private final MemberRepository members = mock(MemberRepository.class);
    private final ServiceSecureRepository keys = mock(ServiceSecureRepository.class);
    private final JwtTokenService tokens = new JwtTokenService(new ObjectMapper(), members, keys, redis);
    private final MemberVo account = MemberVo.builder().memberId("m").userId("dev").userPw("old")
            .role("USER").email("stored").build();
    private final Member member = new Member().toMember(account, "dev");

    @BeforeEach
    void setUp() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        var encoder = Base64.getEncoder();
        when(keys.findById("auth")).thenReturn(Optional.of(ServiceSecureVo.builder()
                .publicKey(encoder.encodeToString(pair.getPublic().getEncoded()))
                .privateKey(encoder.encodeToString(pair.getPrivate().getEncoded())).build()));
        tokens.initServiceKey();
        when(members.findUserByMemberId("m")).thenReturn(Optional.of(List.of(account)));
        when(redis.getFromRedis(anyString())).thenAnswer(call -> values.get(call.getArgument(0)));
        when(redis.getListFromRedis(anyString())).thenAnswer(call -> lists.getOrDefault(call.getArgument(0), List.of()));
        doAnswer(call -> values.put(call.getArgument(0), call.getArgument(1)))
                .when(redis).saveToRedis(anyString(), anyString());
        doAnswer(call -> values.put(call.getArgument(0), call.getArgument(1)))
                .when(redis).saveToRedis(anyString(), anyString(), anyLong());
        doAnswer(call -> {
            List<String> stored = lists.computeIfAbsent(call.getArgument(0), k -> new ArrayList<>());
            stored.add(call.getArgument(1));
            return null;
        }).when(redis).saveListToRedis(anyString(), anyString(), anyLong());
        doAnswer(call -> {
            values.remove(call.getArgument(0));
            lists.remove(call.getArgument(0));
            return null;
        }).when(redis).deleteFromRedis(anyString());
    }

    private void rejected(String refresh) {
        var error = assertThrows(CommonErrorException.class, () -> tokens.validateRefreshToken(refresh, "m"));
        assertEquals(ErrorStatus.REFRESH_TOKEN_VERIFY_FAIL, error.getErrorStatus());
    }

    @Test
    void passwordChangeRevokesBothTokenTypesAndAllowsFreshLogin() {
        String access = tokens.createAccessToken(member, tokens.getServicePrivateKey());
        String first = tokens.createRefreshToken(member);
        String second = tokens.createRefreshToken(member);
        assertEquals("m", tokens.verifyToken(access).getMemberId());
        assertEquals("m", values.get("auth:rt:" + first));

        when(members.resetUserPassword(eq("m"), eq("old"), eq("stored"), anyString())).thenReturn(1);
        var users = new UserService(tokens, null, members, null, null, null);
        users.resetPassword(account, "replacement-password");
        assertThrows(CommonErrorException.class, () -> tokens.verifyToken(access));
        rejected(first);
        rejected(second);

        String fresh = tokens.createRefreshToken(member);
        var rotated = tokens.validateRefreshToken(fresh, "m");
        assertEquals("m", tokens.verifyToken(rotated.getAccessToken()).getMemberId());
        rejected(fresh);
        tokens.revokeSessions("m");
        rejected(rotated.getRefreshToken());
        rejected(first);
    }

    @Test
    void resetDuringRefreshDoesNotReturnANewSession() {
        String refresh = tokens.createRefreshToken(member);
        when(members.findUserByMemberId("m")).thenAnswer(call -> {
            tokens.revokeSessions("m");
            return Optional.of(List.of(account));
        });
        rejected(refresh);
        assertTrue(values.keySet().stream().noneMatch(key -> key.startsWith("auth:rt:")));
    }
}
