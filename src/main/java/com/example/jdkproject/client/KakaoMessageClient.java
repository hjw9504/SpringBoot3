package com.example.jdkproject.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "kakaoMessageClient", url = "https://kapi.kakao.com")
public interface KakaoMessageClient {

    @PostMapping(value = "/v2/api/talk/memo/default/send",
                 consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    String sendMemo(@RequestHeader("Authorization") String authorization,
                    @RequestParam("template_object") String templateObject);
}