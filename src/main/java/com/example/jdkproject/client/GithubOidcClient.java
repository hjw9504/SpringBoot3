package com.example.jdkproject.client;

import com.example.jdkproject.domain.thirdparty.OAuthTokenResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "githubOidcClient", url = "https://api.github.com")
public interface GithubOidcClient {
    @GetMapping(value = "/user")
    OAuthTokenResponse verifyIdToken(@RequestHeader("Authorization") String authorization);
}

