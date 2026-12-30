package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Member;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.PasskeyResponse;
import com.example.jdkproject.service.KafkaProducer;
import com.example.jdkproject.service.PasskeyService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/passkey")
public class PasskeyController {
    private final PasskeyService passkeyService;
    private final KafkaProducer kafkaProducer;

    private final static int SUCCESS = 0;

    @TokenCheck
    @GetMapping
    public Response<List<PasskeyResponse>> getPasskeys(HttpServletRequest request) {
        JtiInfo jtiInfo = (JtiInfo) request.getAttribute("jtiInfo");
        log.info("Passkey list request - memberId: {}", jtiInfo.getMemberId());

        List<PasskeyResponse> passkeys = passkeyService.getPasskeys(jtiInfo.getMemberId());

        return new Response<>(passkeys, HttpStatus.OK, SUCCESS);
    }

    @TokenCheck
    @DeleteMapping(value = "/{id}")
    public Response<String> deletePasskey(HttpServletRequest request,
                                          @PathVariable Long id) {
        JtiInfo jtiInfo = (JtiInfo) request.getAttribute("jtiInfo");
        log.info("Passkey delete request - memberId: {}, passkeyId: {}", jtiInfo.getMemberId(), id);

        passkeyService.deletePasskey(jtiInfo.getMemberId(), id);

        return new Response<>("success", HttpStatus.OK, SUCCESS);
    }

    @GetMapping(value = "/login/options")
    public Response<JsonNode> getLoginOptions(
            @RequestParam(value = "user_id", required = false) String userId) {
        log.info("Passkey login options request - userId: {}", userId);

        JsonNode options = passkeyService.generateLoginOptions(userId);

        return new Response<>(options, HttpStatus.OK, SUCCESS);
    }

    @PostMapping(value = "/login/verify", consumes = APPLICATION_JSON_VALUE, produces = APPLICATION_JSON_VALUE)
    public Response<Member> verifyLogin(@RequestBody String body) {
        log.info("Passkey login verify request");

        Member member = passkeyService.verifyLogin(body);

        //login message
        kafkaProducer.sendMessage(member);

        return new Response<>(member, HttpStatus.OK, SUCCESS);
    }

    @TokenCheck
    @GetMapping(value = "/register/options")
    public Response<JsonNode> getRegisterOptions(HttpServletRequest request) {
        JtiInfo jtiInfo = (JtiInfo) request.getAttribute("jtiInfo");
        log.info("Passkey register options request - memberId: {}", jtiInfo.getMemberId());

        JsonNode options = passkeyService.generateRegisterOptions(jtiInfo.getMemberId());

        return new Response<>(options, HttpStatus.OK, SUCCESS);
    }

    @TokenCheck
    @PostMapping(value = "/register/verify", consumes = APPLICATION_JSON_VALUE, produces = APPLICATION_JSON_VALUE)
    public Response<String> verifyRegistration(HttpServletRequest request,
                                               @RequestBody String body) {
        JtiInfo jtiInfo = (JtiInfo) request.getAttribute("jtiInfo");
        log.info("Passkey register verify request - memberId: {}", jtiInfo.getMemberId());

        passkeyService.verifyRegistration(jtiInfo.getMemberId(), body);

        return new Response<>("success", HttpStatus.OK, SUCCESS);
    }
}
