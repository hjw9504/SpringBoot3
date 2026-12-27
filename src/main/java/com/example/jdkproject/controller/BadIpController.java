package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.BadIpRequest;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.entity.BadIpVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.service.BadIpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bad-ip")
@RequiredArgsConstructor
public class BadIpController {

    private final BadIpService service;

    @TokenCheck
    @PostMapping
    public Response<BadIpVo> register(HttpServletRequest request, @Valid @RequestBody BadIpRequest input) {
        checkAdmin(request);
        return new Response<>(service.register(input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @DeleteMapping("/{ip}")
    public Response<Void> delete(HttpServletRequest request, @PathVariable String ip) {
        checkAdmin(request);
        service.delete(ip);
        return new Response<>(HttpStatus.OK, 0);
    }

    private void checkAdmin(HttpServletRequest request) {
        JtiInfo user = (JtiInfo) request.getAttribute("jtiInfo");
        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
    }
}
