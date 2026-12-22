package com.example.jdkproject;

import com.example.jdkproject.annotation.TokenCheckAspect;
import com.example.jdkproject.controller.ControllerAdvice;
import com.example.jdkproject.controller.StudyPageController;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.entity.StudyPageVo;
import com.example.jdkproject.repository.StudyPageRepository;
import com.example.jdkproject.service.JwtTokenService;
import com.example.jdkproject.service.StudyPageService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

class StudyPageApiTests {
    private static final String INPUT = """
            {"categoryId":2,"title":"JPA","content":{"blocks":[{"text":"본문"}]},"tags":["Java"]}
            """;
    private final StudyPageRepository repository = mock(StudyPageRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        JwtTokenService tokens = mock(JwtTokenService.class);
        when(tokens.verifyToken("admin")).thenReturn(JtiInfo.builder().role("ADMIN").build());
        when(tokens.verifyToken("user")).thenReturn(JtiInfo.builder().role("USER").build());
        AspectJProxyFactory factory = new AspectJProxyFactory(new StudyPageController(new StudyPageService(repository)));
        factory.addAspect(new TokenCheckAspect(tokens));
        StudyPageController controller = factory.getProxy();
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ControllerAdvice()).build();
    }

    @Test
    void adminCreatesDraftOrPublishedPage() throws Exception {
        when(repository.save(any(StudyPageVo.class))).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/study-page").header("Authorization", "Bearer admin")
                        .contentType("application/json").content(INPUT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData.content.blocks[0].text").value("본문"))
                .andExpect(jsonPath("$.resultData.tags[0]").value("Java"))
                .andExpect(jsonPath("$.resultData.viewCount").value(0))
                .andExpect(jsonPath("$.resultData.isPublished").value(false));
        mvc.perform(post("/study-page").header("Authorization", "Bearer admin")
                        .contentType("application/json").content(INPUT.replace("\"title\"", "\"isPublished\":true,\"title\"")))
                .andExpect(jsonPath("$.resultData.isPublished").value(true));
    }

    @Test
    void requiresTokenAndRestrictsCreation() throws Exception {
        mvc.perform(get("/study-page")).andExpect(status().isBadRequest());
        mvc.perform(post("/study-page").header("Authorization", "Bearer user")
                        .contentType("application/json").content(INPUT))
                .andExpect(status().isForbidden());
        verifyNoInteractions(repository);
    }

    @Test
    void filtersListAndHidesDraftDetails() throws Exception {
        StudyPageRequest input = new ObjectMapper().readValue(INPUT, StudyPageRequest.class);
        StudyPageVo draft = new StudyPageVo(input);
        StudyPageVo published = new StudyPageVo(new StudyPageRequest(2L, "Java", input.content(), null, null, true));
        when(repository.findVisible(2L, false)).thenReturn(List.of(published));
        when(repository.findVisible(null, true)).thenReturn(List.of(draft, published));
        when(repository.findById(1L)).thenReturn(Optional.of(draft));
        when(repository.findById(2L)).thenReturn(Optional.of(published));
        mvc.perform(get("/study-page?categoryId=2").header("Authorization", "Bearer user"))
                .andExpect(jsonPath("$.resultData[0].title").value("Java"));
        mvc.perform(get("/study-page").header("Authorization", "Bearer admin"))
                .andExpect(jsonPath("$.resultData.length()").value(2));
        mvc.perform(get("/study-page/1").header("Authorization", "Bearer user")).andExpect(status().isNotFound());
        mvc.perform(get("/study-page/1").header("Authorization", "Bearer admin"))
                .andExpect(jsonPath("$.resultData.title").value("JPA"));
        mvc.perform(get("/study-page/2").header("Authorization", "Bearer user"))
                .andExpect(jsonPath("$.resultData.title").value("Java"));
        mvc.perform(get("/study-page/3").header("Authorization", "Bearer admin")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        for (String body : List.of("{}", INPUT.replace("JPA", " "), INPUT.replace("JPA", "a".repeat(256)),
                INPUT.replace("\"categoryId\":2,", ""), INPUT.replace("\"content\"", "\"content\":null,\"unused\""))) {
            mvc.perform(post("/study-page").header("Authorization", "Bearer admin")
                            .contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/study-page").header("Authorization", "Bearer admin")
                        .contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(108));
        for (String url : List.of("/study-page/abc", "/study-page?categoryId=abc")) {
            mvc.perform(get(url).header("Authorization", "Bearer user"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(108));
        }
        verifyNoInteractions(repository);
    }
}
