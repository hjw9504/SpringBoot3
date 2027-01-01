package com.example.jdkproject.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Slf4j
@Component
public class LoggingFilter extends OncePerRequestFilter {

    private static final Pattern MASK_PATTERN = Pattern.compile(
            "(\"user_pw\"\\s*:\\s*\")([^\"]*)(\")",
            Pattern.CASE_INSENSITIVE
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

        long start = System.currentTimeMillis();
        filterChain.doFilter(requestWrapper, responseWrapper);
        long duration = System.currentTimeMillis() - start;

        String clientIp = getClientIp(request);
        String requestBody = maskSensitive(new String(requestWrapper.getContentAsByteArray(), StandardCharsets.UTF_8));
        String responseBody = new String(responseWrapper.getContentAsByteArray(), StandardCharsets.UTF_8);

        String queryString = request.getQueryString();
        String params = (queryString != null) ? "?" + queryString : "";

        log.info("[REQUEST] {} {} {}{} | body={}", clientIp, request.getMethod(), request.getRequestURI(), params, requestBody);
        log.info("[RESPONSE] {} {} {} | status={} | {}ms | body={}", clientIp, request.getMethod(), request.getRequestURI(), response.getStatus(), duration, responseBody);

        responseWrapper.copyBodyToResponse();
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) ip = request.getHeader("X-Real-IP");
        if (ip == null || ip.isBlank()) ip = request.getRemoteAddr();
        if (ip != null && ip.contains(",")) ip = ip.split(",")[0].trim();
        return ip;
    }

    private String maskSensitive(String body) {
        return MASK_PATTERN.matcher(body).replaceAll("$1*****$3");
    }
}
