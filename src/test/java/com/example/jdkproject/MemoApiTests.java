package com.example.jdkproject;

import com.example.jdkproject.annotation.TokenCheckAspect;
import com.example.jdkproject.controller.ControllerAdvice;
import com.example.jdkproject.controller.MemoController;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.entity.MemoVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemoRepository;
import com.example.jdkproject.service.JwtTokenService;
import com.example.jdkproject.service.MemoService;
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

class MemoApiTests {
    private static final String INPUT = """
            {"memberId":"other","title":"회의","category":"업무","body":"일정 확인"}
            """;
    private final MemoRepository repository = mock(MemoRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        JwtTokenService tokens = mock(JwtTokenService.class);
        when(tokens.verifyToken("valid")).thenReturn(JtiInfo.builder().memberId("me").build());
        when(tokens.verifyToken("invalid")).thenThrow(new CommonErrorException(ErrorStatus.TOKEN_VERIFY_FAIL));
        AspectJProxyFactory factory = new AspectJProxyFactory(new MemoController(new MemoService(repository)));
        factory.addAspect(new TokenCheckAspect(tokens));
        MemoController controller = factory.getProxy();
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ControllerAdvice()).build();
    }

    @Test
    void requiresToken() throws Exception {
        mvc.perform(get("/memo")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(103));
        mvc.perform(get("/memo").header("Authorization", "Bearer invalid"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(201));
        verifyNoInteractions(repository);
    }

    @Test
    void usesOwnerFromTokenForEveryOperation() throws Exception {
        when(repository.save(any(MemoVo.class))).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/memo").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultData.memberId").value("me"))
                .andExpect(jsonPath("$.resultData.registerTime").isNotEmpty());

        MemoVo memo = new MemoVo("me", "old", null, "text");
        when(repository.findAllByMemberIdOrderByIdDesc("me")).thenReturn(List.of(memo));
        when(repository.findByIdAndMemberId(4L, "me")).thenReturn(Optional.of(memo));
        mvc.perform(get("/memo").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.resultData[0].title").value("old"));
        mvc.perform(get("/memo/4").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.resultData.body").value("text"));
        mvc.perform(put("/memo/4").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(jsonPath("$.resultData.title").value("회의"))
                .andExpect(jsonPath("$.resultData.memberId").value("me"))
                .andExpect(jsonPath("$.resultData.registerTime").value(memo.getRegisterTime()));
        mvc.perform(delete("/memo/4").header("Authorization", "Bearer valid")).andExpect(status().isOk());
        verify(repository).delete(memo);
    }

    @Test
    void inaccessibleMemoIsHidden() throws Exception {
        mvc.perform(get("/memo/7").header("Authorization", "Bearer valid")).andExpect(status().isNotFound());
        mvc.perform(put("/memo/7").header("Authorization", "Bearer valid").contentType("application/json").content(INPUT))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/memo/7").header("Authorization", "Bearer valid")).andExpect(status().isNotFound());
        verify(repository, times(3)).findByIdAndMemberId(7L, "me");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsBlankOrOversizedFields() throws Exception {
        for (String title : List.of(" ", "a".repeat(256))) {
            mvc.perform(post("/memo").header("Authorization", "Bearer valid")
                    .contentType("application/json").content(INPUT.replace("회의", title)))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(repository);
    }
}
