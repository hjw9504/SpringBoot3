package com.example.jdkproject.dto;

import com.example.jdkproject.entity.PasskeyCredentialVo;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Getter
@Builder
public class PasskeyResponse {
    private Long id;

    @JsonProperty("credentialId")
    private String credentialId;

    private List<String> transports;

    @JsonProperty("registerTime")
    private LocalDateTime registerTime;

    public static PasskeyResponse from(PasskeyCredentialVo vo) {
        return PasskeyResponse.builder()
                .id(vo.getId())
                .credentialId(vo.getCredentialId())
                .transports(vo.getTransports() != null
                        ? Arrays.asList(vo.getTransports().split(","))
                        : null)
                .registerTime(vo.getRegisterTime())
                .build();
    }
}
