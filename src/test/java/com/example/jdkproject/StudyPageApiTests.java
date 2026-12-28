package com.example.jdkproject;

import com.example.jdkproject.annotation.TokenCheckAspect;
import com.example.jdkproject.controller.ControllerAdvice;
import com.example.jdkproject.controller.StudyPageController;
import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.dto.StudyPageSummary;
import com.example.jdkproject.entity.StudyPageVo;
import com.example.jdkproject.repository.StudyPageRepository;
import com.example.jdkproject.service.JwtTokenService;
import com.example.jdkproject.service.StudyPageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
        mvc.perform(post("/study-page").contentType("application/json").content(INPUT))
                .andExpect(status().isBadRequest());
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
        var summary = new StudyPageSummary(2L, 2L, "Java", null, null, 0, true, null, null);
        when(repository.findVisible(2L, false)).thenReturn(List.of(summary));
        when(repository.findById(1L)).thenReturn(Optional.of(draft));
        when(repository.findById(2L)).thenReturn(Optional.of(published));
        mvc.perform(get("/study-page?categoryId=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData[0].title").value("Java"))
                .andExpect(jsonPath("$.resultData[0].content").doesNotExist());
        mvc.perform(get("/study-page/1")).andExpect(status().isNotFound());
        mvc.perform(get("/study-page/1").requestAttr("jtiInfo", JtiInfo.builder().role("ADMIN").build()))
                .andExpect(jsonPath("$.resultData.title").value("JPA"));
        mvc.perform(get("/study-page/2"))
                .andExpect(jsonPath("$.resultData.content.blocks[0].text").value("본문"));
        mvc.perform(get("/study-page/3")).andExpect(status().isNotFound());
    }

    @Test
    void preservesPublicArrayWithoutPagingParameters() throws Exception {
        when(repository.findVisible(null, false)).thenReturn(List.of());
        mvc.perform(get("/study-page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData").isArray());
    }

    @Test
    void returnsPageOfVisibleSummariesWithCategoryTotals() throws Exception {
        var request = PageRequest.of(1, 1);
        var row = new StudyPageSummary(274L, 20L, "DOM", "요약", null, 2, true, null, null);
        when(repository.findVisiblePage(20L, false, request)).thenReturn(new PageImpl<>(List.of(row), request, 3));
        mvc.perform(get("/study-page?categoryId=20&page=1&size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData.content.length()").value(1))
                .andExpect(jsonPath("$.resultData.content[0].pageId").value(274))
                .andExpect(jsonPath("$.resultData.content[0].content").doesNotExist())
                .andExpect(jsonPath("$.resultData.page").value(1))
                .andExpect(jsonPath("$.resultData.size").value(1))
                .andExpect(jsonPath("$.resultData.totalElements").value(3))
                .andExpect(jsonPath("$.resultData.totalPages").value(3))
                .andExpect(jsonPath("$.resultData.first").value(false))
                .andExpect(jsonPath("$.resultData.last").value(false))
                .andExpect(jsonPath("$.resultData.hasNext").value(true))
                .andExpect(jsonPath("$.resultData.hasPrevious").value(true));
    }

    @Test
    void appliesPagingDefaultsAndHandlesEmptyPages() throws Exception {
        var first = PageRequest.of(0, 100);
        var pastEnd = PageRequest.of(3, 8);
        when(repository.findVisiblePage(null, true, first)).thenReturn(new PageImpl<>(List.of(), first, 0));
        when(repository.findVisiblePage(null, false, pastEnd)).thenReturn(new PageImpl<>(List.of(), pastEnd, 9));
        mvc.perform(get("/study-page?size=100").requestAttr("jtiInfo", JtiInfo.builder().role("ADMIN").build()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData.page").value(0))
                .andExpect(jsonPath("$.resultData.first").value(true))
                .andExpect(jsonPath("$.resultData.totalPages").value(0));
        mvc.perform(get("/study-page?page=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultData.size").value(8))
                .andExpect(jsonPath("$.resultData.content").isEmpty())
                .andExpect(jsonPath("$.resultData.totalElements").value(9))
                .andExpect(jsonPath("$.resultData.last").value(true))
                .andExpect(jsonPath("$.resultData.hasNext").value(false));
    }

    @Test
    void rejectsInvalidPagingBeforeQuerying() throws Exception {
        for (String params : List.of("page=-1", "size=0", "size=101", "page=abc", "size=1.5",
                "page=2147483647&size=8", "page=2147483648")) {
            mvc.perform(get("/study-page?" + params))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(108));
        }
        verifyNoInteractions(repository);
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
