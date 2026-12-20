package com.example.jdkproject.service;

import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PasswordRecoveryService {
    private final MemberRepository members;
    private final UserService users;
    private final EmailService mail;
    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    private long incrementWithTtl(String key, long ttlSeconds) {
        Long count = redis.opsForValue().increment(key);
        if (Long.valueOf(1L).equals(count)) {
            redis.expire(key, Duration.ofSeconds(ttlSeconds));
        }
        return count != null ? count : 0L;
    }

    private boolean consumeTicket(String ticketKey, String attemptKey, String ticket, String suffix) {
        String value = redis.opsForValue().get(ticketKey);
        if (value == null || !value.startsWith(ticket)) return false;

        if (value.equals(ticket + ":" + suffix)) {
            redis.delete(ticketKey);
            return true;
        }

        long count = incrementWithTtl(attemptKey, 600);
        if (count >= 5) redis.delete(ticketKey);
        return false;
    }

    private MemberVo find(String id) {
        MemberVo member = members.findUserByUserId(id.trim());
        if (member == null) throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
        return member;
    }

    private String verifiedAddress(MemberVo member, String email) {
        String address = users.recoveryEmail(member).trim();
        if (!address.equalsIgnoreCase(email.trim())) throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
        return address;
    }

    public String send(String id, String email) {
        MemberVo member = find(id);
        String key = "recovery:" + member.getMemberId();

        long requests = incrementWithTtl(key + ":requests", 3600);
        if (requests > 15) throw new CommonErrorException(ErrorStatus.EXCEEDED_EMAIL_TOKEN);

        String address = verifiedAddress(member, email);
        if (!Boolean.TRUE.equals(
                redis.opsForValue().setIfAbsent(key + ":wait", "1", Duration.ofSeconds(60)))) {
            throw new CommonErrorException(ErrorStatus.EXCEEDED_EMAIL_TOKEN);
        }

        long sent = incrementWithTtl(key + ":sent", 3600);
        if (sent > 5) throw new CommonErrorException(ErrorStatus.EXCEEDED_EMAIL_TOKEN);

        String ticket = UUID.randomUUID().toString();
        String code = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
        redis.opsForValue().set(key, ticket + ":" + code + ":" + member.getEmail(), Duration.ofMinutes(10));
        mail.sendRecoveryCode(address, code);
        return ticket;
    }

    @Transactional
    public void reset(String id, String email, String ticket, String code, String password) {
        MemberVo member = find(id);
        String key = "recovery:" + member.getMemberId();

        if (!consumeTicket(key, key + ":tries:" + ticket, ticket, code + ":" + member.getEmail())) {
            throw new CommonErrorException(ErrorStatus.EMAIL_TOKEN_VERIFY_FAIL);
        }

        verifiedAddress(member, email);
        users.resetPassword(member, password);
    }
}
