package com.example.jdkproject.entity;

import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.dto.StudyPageUpdateRequest;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tb_study_page")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyPageVo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "page_id")
    private Long pageId;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(nullable = false)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private JsonNode content;

    @Column(columnDefinition = "text")
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private JsonNode tags;

    @Column(name = "view_count", insertable = false)
    private long viewCount;

    @JsonProperty("isPublished")
    @Column(name = "is_published", nullable = false)
    private boolean published;

    @Generated
    @Column(name = "register_time", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Generated
    @Column(name = "mod_time", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public StudyPageVo(StudyPageRequest input) {
        this.categoryId = input.categoryId();
        this.title = input.title();
        this.content = input.content();
        this.summary = input.summary();
        this.tags = input.tags();
        this.published = input.isPublished();
    }

    public void update(StudyPageUpdateRequest input) {
        this.title = input.title();
        this.content = input.content();
        this.summary = input.summary();
        this.tags = input.tags();
    }
}
