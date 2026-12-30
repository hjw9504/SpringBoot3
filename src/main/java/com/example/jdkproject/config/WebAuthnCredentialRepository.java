package com.example.jdkproject.config;

import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.entity.PasskeyCredentialVo;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.PasskeyCredentialRepository;
import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.AuthenticatorTransport;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import com.yubico.webauthn.data.exception.Base64UrlException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class WebAuthnCredentialRepository implements CredentialRepository {

    private final MemberRepository memberRepository;
    private final PasskeyCredentialRepository passkeyCredentialRepository;

    @Override
    public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
        MemberVo member = memberRepository.findUserByUserId(username);
        if (member == null) return Collections.emptySet();

        return passkeyCredentialRepository.findByMemberId(member.getMemberId()).stream()
                .map(cred -> {
                    try {
                        return PublicKeyCredentialDescriptor.builder()
                                .id(ByteArray.fromBase64Url(cred.getCredentialId()))
                                .transports(parseTransports(cred.getTransports()))
                                .build();
                    } catch (Base64UrlException e) {
                        throw new RuntimeException(e);
                    }
                })
                .collect(Collectors.toSet());
    }

    @Override
    public Optional<ByteArray> getUserHandleForUsername(String username) {
        MemberVo member = memberRepository.findUserByUserId(username);
        if (member == null) return Optional.empty();
        return Optional.of(new ByteArray(member.getMemberId().getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
        String memberId = new String(userHandle.getBytes(), StandardCharsets.UTF_8);
        return memberRepository.findUserByMemberId(memberId)
                .filter(list -> !list.isEmpty())
                .map(list -> list.getFirst().getUserId());
    }

    @Override
    public Optional<RegisteredCredential> lookup(ByteArray credentialId, ByteArray userHandle) {
        String credIdBase64Url = credentialId.getBase64Url();
        return passkeyCredentialRepository.findByCredentialId(credIdBase64Url)
                .map(cred -> toRegisteredCredential(cred, credentialId, userHandle));
    }

    @Override
    public Set<RegisteredCredential> lookupAll(ByteArray credentialId) {
        String credIdBase64Url = credentialId.getBase64Url();
        return passkeyCredentialRepository.findByCredentialId(credIdBase64Url)
                .map(cred -> {
                    ByteArray userHandle = new ByteArray(cred.getMemberId().getBytes(StandardCharsets.UTF_8));
                    return toRegisteredCredential(cred, credentialId, userHandle);
                })
                .map(Set::of)
                .orElse(Collections.emptySet());
    }

    private RegisteredCredential toRegisteredCredential(PasskeyCredentialVo cred, ByteArray credentialId, ByteArray userHandle) {
        return RegisteredCredential.builder()
                .credentialId(credentialId)
                .userHandle(userHandle)
                .publicKeyCose(ByteArray.fromBase64(cred.getPublicKey()))
                .signatureCount(cred.getSignCount())
                .build();
    }

    private Set<AuthenticatorTransport> parseTransports(String transports) {
        if (transports == null || transports.isBlank()) return Collections.emptySet();
        return Arrays.stream(transports.split(","))
                .map(String::trim)
                .map(AuthenticatorTransport::of)
                .collect(Collectors.toSet());
    }
}
