package com.example.jdkproject.service;

import com.example.jdkproject.domain.Member;
import com.example.jdkproject.dto.IDPLoginDto;
import com.example.jdkproject.dto.IdpUser;
import com.example.jdkproject.dto.UserDto;
import com.example.jdkproject.entity.MemberChannelVo;
import com.example.jdkproject.entity.MemberSecureVo;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemberChannelRepository;
import com.example.jdkproject.repository.MemberRepository;
import com.example.jdkproject.repository.MemberSecureRepository;
import io.micrometer.common.util.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import java.io.UnsupportedEncodingException;
import java.security.*;
import java.security.spec.InvalidKeySpecException;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@RequiredArgsConstructor
@Service
public class UserService {
    private final JwtTokenService jwtTokenService;
    private final OAuthService oAuthService;
    private final MemberRepository memberRepository;
    private final MemberChannelRepository memberChannelRepository;
    private final MemberSecureRepository memberSecureRepository;
    private final EmailService emailService;

    @Value("${password.salt}")
    private String passwordSalt;

    private final static String PROFILE_IMAGE_PREFIX = "https://api.dicebear.com/7.x/lorelei/svg?seed=";

    public List<Member> checkId(String id, String memberId) {
        try {
            List<Member> memberList = new ArrayList<>();

            if ("ALL".equals(id)) {
                List<MemberVo> members = memberRepository.findAllUser();
                for (MemberVo memberVo : members) {
                    PrivateKey userPrivateKey = getUserPrivateKey(memberVo.getMemberId());
                    String encEmail = memberVo.getEmail();
                    String email = StringUtils.isNotBlank(encEmail) ? decryptRSA(encEmail, userPrivateKey) : null;
                    Member member = new Member(memberVo.getUserId(), memberVo.getName(), email, memberVo.getPhone(), memberVo.getNickname(), memberVo.getRegisterTime(), memberVo.getRecentLoginTime(), memberVo.getRole(), memberVo.getUpdateNicknameTime(), memberVo.getProfileImage());
                    memberList.add(member);
                }
                return memberList;
            }

            MemberVo memberVo = memberRepository.findUserByMemberId(memberId)
                    .filter(list -> !list.isEmpty())
                    .map(List::getFirst)
                    .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

            PrivateKey userPrivateKey = getUserPrivateKey(memberVo.getMemberId());
            String encEmail = memberVo.getEmail();
            String email = StringUtils.isNotBlank(encEmail) ? decryptRSA(encEmail, userPrivateKey) : null;
            Member member = new Member(memberVo.getUserId(), memberVo.getName(), email, memberVo.getPhone(), memberVo.getNickname(), memberVo.getRegisterTime(), memberVo.getRecentLoginTime(), memberVo.getRole(), memberVo.getUpdateNicknameTime(), memberVo.getProfileImage());
            memberList.add(member);
            return memberList;
        } catch(Exception e) {
            log.warn("Error while getting user info : ", e);
            return null;
        }
    }

    @Transactional
    public void register(UserDto userDto) throws NoSuchAlgorithmException, NoSuchPaddingException, IllegalBlockSizeException, BadPaddingException, InvalidKeyException {
        // check user id
        Boolean isExistingUser = checkExistPlayer(userDto.getUserId());
        if (isExistingUser) {
            throw new CommonErrorException(ErrorStatus.ALREADY_EXIST);
        }

        //create user id
        String memberId = UUID.randomUUID().toString();

        //pw sha-256
        String userPw = encrypt(userDto.getUserPw());
        userDto.setUserPw(userPw);

        // 유저별 RSA 키 생성
        KeyPair keyPair = genRSAKeyPair();
        PublicKey userPublicKey = keyPair.getPublic();

        String plainEmail = userDto.getEmail();

        if (StringUtils.isNotBlank(userDto.getEmail())) {
            userDto.setEmail(encryptRSA(userDto.getEmail(), userPublicKey));
        }

        if (StringUtils.isNotBlank(userDto.getPhone())) {
            userDto.setPhone(encryptRSA(userDto.getPhone(), userPublicKey));
        }

        userDto.setMemberId(memberId);

        log.info("Member: {}", userDto);

        MemberVo memberVo = MemberVo.builder()
                .memberId(memberId)
                .userId(userDto.getUserId())
                .userPw(userPw)
                .name(userDto.getName())
                .email(userDto.getEmail())
                .phone(userDto.getPhone())
                .nickname(userDto.getNickName())
                .registerTime(LocalDateTime.now())
                .recentLoginTime(null)
                .role("USER")
                .profileImage(PROFILE_IMAGE_PREFIX + RandomStringUtils.randomAlphanumeric(10))
                .updateNicknameTime(null)
                .build();

        memberRepository.save(memberVo);

        // 유저별 키 저장
        MemberSecureVo memberSecureVo = MemberSecureVo.builder()
                .memberId(memberId)
                .publicKey(Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()))
                .privateKey(Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()))
                .build();
        memberSecureRepository.save(memberSecureVo);

        if (StringUtils.isNotBlank(plainEmail)) {
            emailService.sendRegisterEmail(plainEmail, userDto.getName(), userDto.getUserId(), plainEmail, LocalDateTime.now());
        }
    }

    @Transactional
    public void registerIdp(IDPLoginDto dto) {
        try {
            IdpUser idpUser = oAuthService.verifyIDPToken(dto.getState(), dto.getIdpType());

            Optional<MemberChannelVo> idpRegisterResult = memberChannelRepository.findUserByIdpUserIdAndIdpType(idpUser.getIdpUserId(), idpUser.getIdpType());
            if (idpRegisterResult.isPresent()) {
                throw new CommonErrorException(ErrorStatus.ALREADY_EXIST);
            }

            String memberId = UUID.randomUUID().toString();
            String idpUserName = idpUser.getIdpType() + RandomStringUtils.randomNumeric(10);

            // 유저별 RSA 키 생성
            KeyPair keyPair = genRSAKeyPair();
            PublicKey userPublicKey = keyPair.getPublic();

            String encEmail = null;
            if (StringUtils.isNotBlank(dto.getEmail())) {
                encEmail = encryptRSA(dto.getEmail(), userPublicKey);
                dto.setEmail(encEmail);
            }

            MemberVo memberVo = MemberVo.builder()
                    .memberId(memberId)
                    .userId(idpUserName)
                    .userPw(UUID.randomUUID().toString())
                    .name(dto.getName())
                    .email(encEmail)
                    .phone(null)
                    .nickname(idpUser.getIdpType().toUpperCase() + " USER")
                    .registerTime(LocalDateTime.now())
                    .recentLoginTime(null)
                    .role("USER")
                    .profileImage(PROFILE_IMAGE_PREFIX + RandomStringUtils.randomAlphanumeric(10))
                    .updateNicknameTime(null)
                    .build();

            memberRepository.save(memberVo);

            MemberChannelVo memberChannelVo = MemberChannelVo.builder()
                    .memberId(memberId)
                    .idpUserId(idpUser.getIdpUserId())
                    .idpType(idpUser.getIdpType())
                    .registerTime(LocalDateTime.now())
                    .build();
            memberChannelRepository.save(memberChannelVo);

            // 유저별 키 저장
            MemberSecureVo memberSecureVo = MemberSecureVo.builder()
                    .memberId(memberId)
                    .publicKey(Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()))
                    .privateKey(Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()))
                    .build();
            memberSecureRepository.save(memberSecureVo);

        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    public Boolean checkExistPlayer(String userId) {
        MemberVo member = memberRepository.findUserByUserId(userId);

        if (member == null) {
            return false;
        }

        return !member.getRole().equals("ADMIN");
    }

    public Member login(String userId, String userPw) throws NoSuchAlgorithmException, InvalidKeySpecException, NoSuchPaddingException, IllegalBlockSizeException, UnsupportedEncodingException, BadPaddingException, InvalidKeyException {
        MemberVo memberVo = memberRepository.findUserByUserId(userId);
        if (memberVo == null) {
            log.warn("User not Exist");
            throw new CommonErrorException(ErrorStatus.NOT_FOUND);
        }

        Member member = new Member().toMember(memberVo, userId);
        log.info("Member: {}", member.getMemberId());

        String encPw = encrypt(userPw);
        if (!encPw.equals(memberVo.getUserPw())) {
            throw new CommonErrorException(ErrorStatus.WRONG_USER_PASSWORD);
        }

        // 유저별 개인키로 복호화
        PrivateKey userPrivateKey = getUserPrivateKey(memberVo.getMemberId());

        String encEmail = member.getEmail();
        String email = decryptRSA(encEmail, userPrivateKey);
        member.setEmail(email);

        String encPhoneNumber = member.getPhone();
        if (encPhoneNumber != null) {
            member.setPhone(decryptRSA(encPhoneNumber, userPrivateKey));
        }

        // ADMIN은 2차 이메일 인증 필요 - 토큰 발급하지 않음
        if ("ADMIN".equals(memberVo.getRole())) {
            member.setEmail(null);
            member.setPhone(null);
            log.info("2차 이메일 인증 필요: {}", userId);
            return member;
        }

        // JWT 토큰은 서비스 키(auth)로 서명
        String token = jwtTokenService.createAccessToken(member, jwtTokenService.getServicePrivateKey());
        member.setAccessToken(token);

        String refreshToken = jwtTokenService.createRefreshToken(member);
        member.setRefreshToken(refreshToken);

        memberVo.updateMemberLastLoginTime();
        memberRepository.save(memberVo);

        return member;
    }

    public Member loginVerify(String userId, String emailVerifyToken, String authCode) {
        // 1. 멤버 조회 및 비밀번호 인증된 유저인지 확인
        MemberVo memberVo = memberRepository.findUserByUserId(userId);
        if (memberVo == null || !"ADMIN".equals(memberVo.getRole())) {
            throw new CommonErrorException(ErrorStatus.NOT_FOUND);
        }

        // 2. 이메일 복호화 후 기존 /email/verify/code와 동일한 Redis 값으로 인증 코드 검증
        try {
            PrivateKey userPrivateKey = getUserPrivateKey(memberVo.getMemberId());
            String email = decryptRSA(memberVo.getEmail(), userPrivateKey);

            emailService.checkAuthCode(email, emailVerifyToken, authCode);

            // 3. 토큰 발급
            Member member = new Member().toMember(memberVo, memberVo.getUserId());
            member.setEmail(email);

            String encPhoneNumber = memberVo.getPhone();
            if (encPhoneNumber != null) {
                member.setPhone(decryptRSA(encPhoneNumber, userPrivateKey));
            }

            String token = jwtTokenService.createAccessToken(member, jwtTokenService.getServicePrivateKey());
            member.setAccessToken(token);

            String refreshToken = jwtTokenService.createRefreshToken(member);
            member.setRefreshToken(refreshToken);

            memberVo.updateMemberLastLoginTime();
            memberRepository.save(memberVo);

            log.info("2차 인증 완료 - memberId: {}", memberVo.getMemberId());
            return member;
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            log.error("Login verify error: ", e);
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    public Member loginIdp(String idpUserId, String idpType) {
        Optional<MemberChannelVo> memberChannelResult = memberChannelRepository.findUserByIdpUserIdAndIdpType(idpUserId, idpType);
        if (memberChannelResult.isEmpty()) {
            throw new CommonErrorException(ErrorStatus.NOT_FOUND);
        }

        MemberChannelVo memberChannelVo = memberChannelResult.get();

        MemberVo memberVo = memberRepository.findUserByMemberId(memberChannelVo.getMemberId())
                .filter(list -> !list.isEmpty())
                .map(List::getFirst)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));

        Member member = new Member().toMember(memberVo, memberVo.getUserId());

        // JWT 토큰은 서비스 키(auth)로 서명
        String token = jwtTokenService.createAccessToken(member, jwtTokenService.getServicePrivateKey());
        member.setAccessToken(token);

        String refreshToken = jwtTokenService.createRefreshToken(member);
        member.setRefreshToken(refreshToken);

        memberVo.updateMemberLastLoginTime();
        memberRepository.save(memberVo);

        return member;
    }

    String recoveryEmail(MemberVo member) {
        if (StringUtils.isBlank(member.getEmail()) || memberChannelRepository.existsByMemberId(member.getMemberId())) {
            throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
        }
        try {
            return decryptRSA(member.getEmail(), getUserPrivateKey(member.getMemberId()));
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    void resetPassword(MemberVo member, String password) {
        try {
            String next = encrypt(password);
            if (next.equals(member.getUserPw())) {
                throw new CommonErrorException(ErrorStatus.SAME_PASSWORD);
            }
            if (memberRepository.resetUserPassword(member.getMemberId(), member.getUserPw(), member.getEmail(), next) != 1) {
                throw new CommonErrorException(ErrorStatus.EMAIL_TOKEN_VERIFY_FAIL);
            }
            jwtTokenService.revokeSessions(member.getMemberId());
        } catch (NoSuchAlgorithmException e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    public void updateNickName(Member member) {
        MemberVo memberVo = memberRepository.findUserByUserId(member.getUserId());
        if (memberVo == null) {
            log.warn("User not Exist");
            throw new CommonErrorException(ErrorStatus.NOT_FOUND);
        }

        if (memberVo.getUpdateNicknameTime() != null && LocalDateTime.now().minusDays(1).isBefore(memberVo.getUpdateNicknameTime())) {
            log.info("{} {}", LocalDateTime.now().minusDays(1), memberVo.getUpdateNicknameTime());
            throw new CommonErrorException(ErrorStatus.CANNOT_UPDATE_NICKNAME);
        }

        memberVo.updateMemberNickname(member.getNickname());
        memberRepository.save(memberVo);
    }

    private PrivateKey getUserPrivateKey(String memberId) {
        MemberSecureVo memberSecureVo = memberSecureRepository.findById(memberId)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
        return jwtTokenService.getPrivateKeyFromBase64Encrypted(memberSecureVo.getPrivateKey());
    }

    private String encrypt(String text) throws NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update((passwordSalt + text).getBytes());
        return bytesToHex(md.digest());
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder();
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }

    public static KeyPair genRSAKeyPair() throws NoSuchAlgorithmException {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048, new SecureRandom());
        return gen.genKeyPair();
    }

    /**
     * Public Key로 RSA 암호화를 수행
     */
    public static String encryptRSA(String plainText, PublicKey publicKey)
            throws NoSuchPaddingException, NoSuchAlgorithmException, InvalidKeyException,
            BadPaddingException, IllegalBlockSizeException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, publicKey);
        byte[] bytePlain = cipher.doFinal(plainText.getBytes());
        return Base64.getEncoder().encodeToString(bytePlain);
    }

    /**
     * Private Key로 RSA 복호화를 수행
     */
    public static String decryptRSA(String encrypted, PrivateKey privateKey)
            throws NoSuchPaddingException, NoSuchAlgorithmException, InvalidKeyException,
            BadPaddingException, IllegalBlockSizeException, UnsupportedEncodingException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        byte[] byteEncrypted = Base64.getDecoder().decode(encrypted.getBytes());
        cipher.init(Cipher.DECRYPT_MODE, privateKey);
        byte[] bytePlain = cipher.doFinal(byteEncrypted);
        return new String(bytePlain, "utf-8");
    }
}
