package com.example.jdkproject.client;

import com.example.jdkproject.domain.thirdparty.OAuth2Request;
import com.example.jdkproject.domain.thirdparty.OAuth2Response;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.SpringQueryMap;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient(name = "githubAuthClient", url = "https://github.com")
public interface GithubAuthClient {
    @PostMapping(value = "/login/oauth/access_token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, headers = "Accept=application/json")
    OAuth2Response getIdToken(@SpringQueryMap OAuth2Request OAuthRequest);
}

