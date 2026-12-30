package com.example.jdkproject.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "tb_passkey_credential")
public class PasskeyCredentialVo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private String memberId;

    @Column(name = "credential_id", nullable = false, unique = true)
    private String credentialId;

    @Column(name = "public_key", nullable = false, columnDefinition = "TEXT")
    private String publicKey;

    @Column(name = "sign_count", nullable = false)
    private Long signCount;

    @Column(name = "transports")
    private String transports;

    @Column(name = "register_time", nullable = false)
    private LocalDateTime registerTime;

    @Builder
    public PasskeyCredentialVo(String memberId, String credentialId, String publicKey, Long signCount, String transports, LocalDateTime registerTime) {
        this.memberId = memberId;
        this.credentialId = credentialId;
        this.publicKey = publicKey;
        this.signCount = signCount;
        this.transports = transports;
        this.registerTime = registerTime;
    }

    public void updateSignCount(Long signCount) {
        this.signCount = signCount;
    }
}