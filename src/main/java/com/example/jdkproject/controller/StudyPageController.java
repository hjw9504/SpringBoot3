package com.example.jdkproject.controller;

import com.example.jdkproject.annotation.TokenCheck;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.StudyPageList;
import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.dto.StudyPageSummary;
import com.example.jdkproject.dto.StudyPageUpdateRequest;
import com.example.jdkproject.entity.StudyPageVo;
import com.example.jdkproject.service.StudyPageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/study-page")
@RequiredArgsConstructor
public class StudyPageController {
    private final StudyPageService service;

    @TokenCheck
    @PostMapping
    public Response<StudyPageVo> create(HttpServletRequest request, @Valid @RequestBody StudyPageRequest input) {
        return new Response<>(service.create(user(request), input), HttpStatus.OK, 0);
    }

    // Keep the array response for clients that build a full catalog.
    @GetMapping(params = {"!page", "!size"})
    public Response<List<StudyPageSummary>> list(HttpServletRequest request,
                                                 @RequestParam(name = "categoryId", required = false) Long categoryId) {
        return new Response<>(service.list(user(request), categoryId), HttpStatus.OK, 0);
    }

    @GetMapping
    public Response<StudyPageList> page(HttpServletRequest request,
                                        @RequestParam(name = "categoryId", required = false) Long categoryId,
                                        @RequestParam(name = "page", defaultValue = "0") int page,
                                        @RequestParam(name = "size", defaultValue = "8") int size) {
        return new Response<>(service.page(user(request), categoryId, page, size), HttpStatus.OK, 0);
    }

    @GetMapping("/{pageId}")
    public Response<StudyPageVo> get(HttpServletRequest request, @PathVariable("pageId") long pageId) {
        return new Response<>(service.get(user(request), pageId), HttpStatus.OK, 0);
    }

    @TokenCheck
    @PutMapping("/{pageId}")
    public Response<StudyPageVo> update(HttpServletRequest request, @PathVariable("pageId") long pageId,
                                        @Valid @RequestBody StudyPageUpdateRequest input) {
        return new Response<>(service.update(user(request), pageId, input), HttpStatus.OK, 0);
    }

    private JtiInfo user(HttpServletRequest request) {
        return (JtiInfo) request.getAttribute("jtiInfo");
    }
}
