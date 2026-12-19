package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.MyProfileRequest;
import com.example.jdkproject.entity.MyProfileVo;
import com.example.jdkproject.service.MyProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/my-profile")
@RequiredArgsConstructor
public class MyProfileController {
    private final MyProfileService service;

    @TokenCheck
    @PostMapping
    public Response<MyProfileVo> create(HttpServletRequest request, @Valid @RequestBody MyProfileRequest input) {
        return new Response<>(service.create(jtiInfo(request), input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping
    public Response<List<MyProfileVo>> list(HttpServletRequest request) {
        return new Response<>(service.list(jtiInfo(request)), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping("/{id}")
    public Response<MyProfileVo> get(HttpServletRequest request, @PathVariable("id") long id) {
        return new Response<>(service.get(jtiInfo(request), id), HttpStatus.OK, 0);
    }

    @TokenCheck
    @PutMapping("/{id}")
    public Response<MyProfileVo> update(HttpServletRequest request, @PathVariable("id") long id,
                                        @Valid @RequestBody MyProfileRequest input) {
        return new Response<>(service.update(jtiInfo(request), id, input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @DeleteMapping("/{id}")
    public Response<Void> delete(HttpServletRequest request, @PathVariable("id") long id) {
        service.delete(jtiInfo(request), id);
        return new Response<>(HttpStatus.OK, 0);
    }

    private JtiInfo jtiInfo(HttpServletRequest request) {
        return (JtiInfo) request.getAttribute("jtiInfo");
    }
}
