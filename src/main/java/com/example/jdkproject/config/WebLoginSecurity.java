package com.example.jdkproject.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfFilter;

@Configuration
public class WebLoginSecurity {
    @Bean
    ClientRegistrationRepository clients(
            @Value("${member.issuer:http://localhost:8082}") String issuer,
            @Value("${member.web-client-secret}") String secret,
            @Value("${member.web-redirect-uri:http://localhost:8080/login/oauth2/code/member}") String callback) {
        var client = ClientRegistration.withRegistrationId("member")
                .clientId("member-web").clientSecret(secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .scope("openid", "profile").redirectUri(callback)
                .issuerUri(issuer).authorizationUri(issuer + "/oauth2/authorize")
                .tokenUri(issuer + "/oauth2/token").jwkSetUri(issuer + "/oauth2/jwks")
                .userInfoUri(issuer + "/userinfo").userNameAttributeName("sub").build();
        return new InMemoryClientRegistrationRepository(client);
    }

    @Bean
    SecurityFilterChain webLogin(HttpSecurity http, ClientRegistrationRepository clients) throws Exception {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        http.authorizeHttpRequests(auth -> auth.requestMatchers("/web/login").authenticated()
                        .anyRequest().permitAll())
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(request ->
                        CsrfFilter.DEFAULT_CSRF_MATCHER.matches(request)
                        && SecurityContextHolder.getContext().getAuthentication() != null
                        && SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof OidcUser))
                .oauth2Login(login -> login.loginPage("/oauth2/authorization/member")
                        .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                        .failureHandler((request, response, failure) -> response.sendError(401)))
                .logout(logout -> logout.logoutUrl("/web/logout")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)));
        return http.build();
    }

    @Bean
    JwtDecoder memberAccessTokens(@Value("${member.issuer:http://localhost:8082}") String issuer) {
        var decoder = NimbusJwtDecoder.withJwkSetUri(issuer + "/oauth2/jwks").build();
        OAuth2TokenValidator<Jwt> apiToken = jwt ->
                jwt.getAudience() != null && jwt.getAudience().contains("springboot3-api")
                        && jwt.getExpiresAt() != null && jwt.getSubject() != null && !jwt.getSubject().isBlank()
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), apiToken));
        return decoder;
    }
}
