package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.MyCareerRequest;
import com.example.jdkproject.entity.MyCareerVo;
import com.example.jdkproject.service.MyCareerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/my-career")
@RequiredArgsConstructor
public class MyCareerController {
    private final MyCareerService service;

    @TokenCheck
    @PostMapping
    public Response<MyCareerVo> create(HttpServletRequest request, @Valid @RequestBody MyCareerRequest input) {
        return new Response<>(service.create(memberId(request), input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping
    public Response<List<MyCareerVo>> list(HttpServletRequest request) {
        return new Response<>(service.list(memberId(request)), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping("/{id}")
    public Response<MyCareerVo> get(HttpServletRequest request, @PathVariable("id") long id) {
        return new Response<>(service.get(memberId(request), id), HttpStatus.OK, 0);
    }

    @TokenCheck
    @PutMapping("/{id}")
    public Response<MyCareerVo> update(HttpServletRequest request, @PathVariable("id") long id,
                                   @Valid @RequestBody MyCareerRequest input) {
        return new Response<>(service.update(memberId(request), id, input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @DeleteMapping("/{id}")
    public Response<Void> delete(HttpServletRequest request, @PathVariable("id") long id) {
        service.delete(memberId(request), id);
        return new Response<>(HttpStatus.OK, 0);
    }

    private String memberId(HttpServletRequest request) {
        return ((JtiInfo) request.getAttribute("jtiInfo")).getMemberId();
    }
}
