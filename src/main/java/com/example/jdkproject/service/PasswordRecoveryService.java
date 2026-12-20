package com.example.jdkproject.service;

import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PasswordRecoveryService {
    private final MemberRepository members;
    private final UserService users;
    private final EmailService emailService;

    private MemberVo find(String userId) {
        MemberVo member = members.findUserByUserId(userId.trim());
        if (member == null) throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
        return member;
    }

    private void verifiedAddress(MemberVo member, String email) {
        String address = users.recoveryEmail(member).trim();
        if (!address.equalsIgnoreCase(email.trim())) throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
    }

    public String send(String userId, String email) {
        MemberVo member = find(userId);
        verifiedAddress(member, email);
        return emailService.getAuthEmail(email);
    }

    @Transactional
    public void reset(String userId, String email, String emailVerifyToken, String authCode, String password) {
        MemberVo member = find(userId);
        verifiedAddress(member, email);
        emailService.checkAuthCode(email, emailVerifyToken, authCode);
        users.resetPassword(member, password);
    }
}
