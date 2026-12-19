package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.MemoRequest;
import com.example.jdkproject.entity.MemoVo;
import com.example.jdkproject.service.MemoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/memo")
@RequiredArgsConstructor
public class MemoController {
    private final MemoService service;

    @TokenCheck
    @PostMapping
    public Response<MemoVo> create(HttpServletRequest request, @Valid @RequestBody MemoRequest input) {
        return new Response<>(service.create(memberId(request), input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping
    public Response<List<MemoVo>> list(HttpServletRequest request) {
        return new Response<>(service.list((JtiInfo) request.getAttribute("jtiInfo")), HttpStatus.OK, 0);
    }

    @TokenCheck
    @GetMapping("/{id}")
    public Response<MemoVo> get(HttpServletRequest request, @PathVariable("id") long id) {
        return new Response<>(service.getMemoByMemberId((JtiInfo) request.getAttribute("jtiInfo"), id), HttpStatus.OK, 0);
    }

    @TokenCheck
    @PutMapping("/{id}")
    public Response<MemoVo> update(HttpServletRequest request, @PathVariable("id") long id,
                                   @Valid @RequestBody MemoRequest input) {
        return new Response<>(service.update((JtiInfo) request.getAttribute("jtiInfo"), id, input), HttpStatus.OK, 0);
    }

    @TokenCheck
    @DeleteMapping("/{id}")
    public Response<Void> delete(HttpServletRequest request, @PathVariable("id") long id) {
        service.delete((JtiInfo) request.getAttribute("jtiInfo"), id);
        return new Response<>(HttpStatus.OK, 0);
    }

    private String memberId(HttpServletRequest request) {
        return ((JtiInfo) request.getAttribute("jtiInfo")).getMemberId();
    }
}
