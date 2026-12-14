package com.example.jdkproject.controller;

import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.IDPLoginDto;
import com.example.jdkproject.dto.IdpUser;
import com.example.jdkproject.enums.ResponseStatus;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.service.OAuthService;
import com.example.jdkproject.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/oauth")
public class OAuthController {
    private final OAuthService oAuthService;
    private final UserService userService;

    @GetMapping(value = "/{idpType}")
    public RedirectView getIdpOAuthView(@PathVariable String idpType) {
        log.info("idp: {}", idpType);

        String oAuthUrl = oAuthService.getOAuthUrl(idpType);

        return new RedirectView(oAuthUrl);
    }

    @GetMapping(value = "/callback/{idpType}")
    public RedirectView getIdpCallback(@PathVariable String idpType, @RequestParam String code, @RequestParam(required = false) String state) {
        try {
            IDPLoginDto response = oAuthService.getIdToken(idpType, code, state);

            // register 결과 가져오기
            return new RedirectView("https://jungs-auth.dev/idp/result?idp_token="+response.getIdpToken()+"&idp_type="+response.getIdpType());
        } catch (CommonErrorException e) {
            throw e;
        } catch (Exception e) {
            throw new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL);
        }
    }

    @PostMapping(value = "/token/verify/{idpType}")
    @ResponseBody
    public Response<IdpUser> verifyAccessToken(@RequestBody IDPLoginDto dto, @PathVariable String idpType) {
        IdpUser user = oAuthService.verifyIDPToken(dto.getIdpToken(), idpType);
        return new Response<>(user, HttpStatus.OK, ResponseStatus.SUCCESS.getCode());
    }

    @PostMapping(value = "/check/idp/register")
    public Response<Boolean> isIdpRegister(@RequestBody IDPLoginDto dto) {
        return new Response<>(oAuthService.getIdpRegisterResult(dto).isPresent(), HttpStatus.OK, ResponseStatus.SUCCESS.getCode());
    }
}
