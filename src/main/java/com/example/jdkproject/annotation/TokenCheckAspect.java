package com.example.jdkproject.annotation;

import com.example.jdkproject.dto.JtiInfo;
import com.nimbusds.jwt.JWTParser;
import java.text.ParseException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.service.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@RequiredArgsConstructor
@Aspect
@Component
@Slf4j
public class TokenCheckAspect {

    private final JwtTokenService jwtTokenService;
    private final JwtDecoder memberAccessTokens;

    @Around("@annotation(tokenCheck)")
    public Object tokenCheck(ProceedingJoinPoint joinPoint, TokenCheck tokenCheck) throws Throwable {
        try {
            HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder
                    .currentRequestAttributes()).getRequest();
            String token = request.getHeader(HttpHeaders.AUTHORIZATION);

            JtiInfo jtiInfo;
            if (token == null) {
                var authentication = SecurityContextHolder.getContext().getAuthentication();
                if (authentication == null || !(authentication.getPrincipal() instanceof OidcUser user)) {
                    throw new CommonErrorException(ErrorStatus.PARAMETER_NOT_FOUND);
                }
                jtiInfo = JtiInfo.builder().memberId(user.getSubject()).build();
            } else if (token.startsWith("Bearer ") && StringUtils.hasText(token.substring(7))) {
                jtiInfo = verifyBearer(token.substring(7));
            } else {
                throw new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL);
            }
            request.setAttribute("jtiInfo", jtiInfo);
            return joinPoint.proceed();
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.SERVER_ERROR);
        }
    }

    private JtiInfo verifyBearer(String token) {
        try {
            // The issuer selects the verifier. Each verifier authenticates the token independently.
            if ("jungs.com".equals(JWTParser.parse(token).getJWTClaimsSet().getIssuer())) {
                return jwtTokenService.verifyToken(token);
            }
            return JtiInfo.builder().memberId(memberAccessTokens.decode(token).getSubject()).build();
        } catch (ParseException | JwtException e) {
            throw new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL);
        }
    }
}
