package com.example.jdkproject.service;

import com.example.jdkproject.config.OAuthCacheKey;
import com.example.jdkproject.dto.IDPLoginDto;
import com.example.jdkproject.dto.IdpUser;
import com.example.jdkproject.dto.OAuthStateCache;
import com.example.jdkproject.entity.MemberChannelVo;
import com.example.jdkproject.entity.OAuthVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberChannelRepository;
import com.example.jdkproject.repository.OAuthRepository;
import com.example.jdkproject.service.thirdparty.ThirdService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
@Service
public class OAuthService {
    private final OAuthRepository oAuthRepository;
    private final MemberChannelRepository memberChannelRepository;
    private final RedisService redisService;
    private final ObjectMapper objectMapper;

    private final List<ThirdService> thirdServices;
    private final Map<String, ThirdService> serviceMap = new HashMap<>();

    @PostConstruct
    public void init() {
        for (ThirdService service : thirdServices) {
            serviceMap.put(service.getOAuthType(), service);
        }
    }

    public String getOAuthUrl(String idpType) {
        OAuthVo oAuthVo = getIdpOAuth(idpType);
        String state = RandomStringUtils.randomAlphanumeric(32);

        // oauth:{state} 에 idpType만 담아 캐시 저장 (10분 TTL)
        saveStateCache(state, OAuthStateCache.builder().idpType(idpType).build());

        return serviceMap.get(idpType).getOAuthUrl(oAuthVo, state);
    }

    public IDPLoginDto getIdToken(String idpType, String code, String state) {
        // state 검증
        OAuthStateCache cached = getStateCache(state);
        if (cached == null) {
            throw new CommonErrorException(ErrorStatus.INVALID_OAUTH_STATE);
        }

        OAuthVo oAuthVo = getIdpOAuth(idpType);
        String idpToken = serviceMap.get(idpType).getOAuthResponse(oAuthVo, code, state);

        // oauth:{state} 에 idpType + idpToken 갱신 저장 (10분 TTL)
        saveStateCache(state, OAuthStateCache.builder().idpType(idpType).idpToken(idpToken).build());

        return IDPLoginDto.builder()
                .state(state)
                .idpType(oAuthVo.getIdpType())
                .build();
    }

    public IdpUser verifyIDPToken(String state, String idpType) {
        OAuthStateCache cached = getStateCache(state);
        if (cached == null || cached.getIdpToken() == null) {
            log.warn("[OAuth] verifyIDPToken - 캐시 없음 또는 idpToken 없음: state={}", state);
            throw new CommonErrorException(ErrorStatus.INVALID_OAUTH_STATE);
        }

        String sub = serviceMap.get(idpType).verifyIDPToken(cached.getIdpToken());

        return IdpUser.builder()
                .idpUserId(sub)
                .idpType(idpType)
                .build();
    }

    public Optional<MemberChannelVo> getIdpRegisterResult(IDPLoginDto dto) {
        IdpUser idpUser = verifyIDPToken(dto.getState(), dto.getIdpType());
        return memberChannelRepository.findUserByIdpUserIdAndIdpType(idpUser.getIdpUserId(), idpUser.getIdpType());
    }

    private void saveStateCache(String state, OAuthStateCache cache) {
        try {
            String json = objectMapper.writeValueAsString(cache);
            redisService.saveToRedis(OAuthCacheKey.stateKey(state), json, OAuthCacheKey.STATE_TTL);
        } catch (JsonProcessingException e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    private OAuthStateCache getStateCache(String state) {
        String json = (String) redisService.getFromRedis(OAuthCacheKey.stateKey(state));
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, OAuthStateCache.class);
        } catch (JsonProcessingException e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    private OAuthVo getIdpOAuth(String idpType) {
        return Optional.ofNullable(oAuthRepository.findIdpOAuth(idpType))
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }
}
