package com.example.jdkproject;

import com.example.jdkproject.annotation.TokenCheckAspect;
import com.example.jdkproject.controller.ControllerAdvice;
import com.example.jdkproject.controller.MyCareerController;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.entity.MyCareerVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MyCareerRepository;
import com.example.jdkproject.service.JwtTokenService;
import com.example.jdkproject.service.MyCareerService;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MyCareerApiTests {
    private static final String INPUT = """
            {"member_id":"other","title":"백엔드","status":"지원","link":"https://example.com",
             "memo":"일정 확인","end_date":"2026-12-31"}
            """;
    private final MyCareerRepository repository = mock(MyCareerRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        JwtTokenService tokens = mock(JwtTokenService.class);
        when(tokens.verifyToken("valid")).thenReturn(JtiInfo.builder().memberId("me").build());
        when(tokens.verifyToken("invalid")).thenThrow(new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL));
        AspectJProxyFactory factory = new AspectJProxyFactory(new MyCareerController(new MyCareerService(repository)));
        factory.addAspect(new TokenCheckAspect(tokens));
        MyCareerController controller = factory.getProxy();
        var mapper = Jackson2ObjectMapperBuilder.json()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setControllerAdvice(new ControllerAdvice()).build();
    }

    @Test
    void requiresToken() throws Exception {
        mvc.perform(get("/my-career")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error_code").value(103));
        mvc.perform(get("/my-career").header("Authorization", "Bearer invalid"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error_code").value(201));
        verifyNoInteractions(repository);
    }

    @Test
    void usesOwnerFromTokenForEveryOperation() throws Exception {
        when(repository.save(any(MyCareerVo.class))).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/my-career").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result_data.member_id").value("me"))
                .andExpect(jsonPath("$.result_data.register_time").isNotEmpty());

        MyCareerVo career = new MyCareerVo("me", "old", null, null, "text", null);
        String registered = career.getRegisterTime();
        when(repository.findAllByMemberIdOrderByIdDesc("me")).thenReturn(List.of(career));
        when(repository.findByIdAndMemberId(4L, "me")).thenReturn(Optional.of(career));
        mvc.perform(get("/my-career").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.result_data[0].title").value("old"));
        mvc.perform(get("/my-career/4").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.result_data.memo").value("text"));
        mvc.perform(put("/my-career/4").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(jsonPath("$.result_data.title").value("백엔드"))
                .andExpect(jsonPath("$.result_data.memo").value("일정 확인"))
                .andExpect(jsonPath("$.result_data.status").value("지원"))
                .andExpect(jsonPath("$.result_data.link").value("https://example.com"))
                .andExpect(jsonPath("$.result_data.end_date").value("2026-12-31"))
                .andExpect(jsonPath("$.result_data.member_id").value("me"))
                .andExpect(jsonPath("$.result_data.register_time").value(registered));
        mvc.perform(delete("/my-career/4").header("Authorization", "Bearer valid")).andExpect(status().isOk());
        verify(repository).delete(career);
    }

    @Test
    void inaccessibleMyCareerIsHidden() throws Exception {
        mvc.perform(get("/my-career/7").header("Authorization", "Bearer valid")).andExpect(status().isNotFound());
        mvc.perform(put("/my-career/7").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/my-career/7").header("Authorization", "Bearer valid")).andExpect(status().isNotFound());
        verify(repository, times(3)).findByIdAndMemberId(7L, "me");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsBlankOrOversizedFields() throws Exception {
        for (String input : List.of(INPUT.replace("백엔드", " "), INPUT.replace("백엔드", "a".repeat(256)),
                INPUT.replace("지원", "a".repeat(101)), INPUT.replace("일정 확인", "a".repeat(501)),
                INPUT.replace("https://example.com", "a".repeat(256)), INPUT.replace("2026-12-31", "a".repeat(256)))) {
            mvc.perform(post("/my-career").header("Authorization", "Bearer valid")
                    .contentType("application/json").content(input))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(repository);
    }
}
