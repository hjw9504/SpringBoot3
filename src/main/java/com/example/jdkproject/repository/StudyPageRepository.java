package com.example.jdkproject.repository;

import com.example.jdkproject.dto.StudyPageSummary;
import com.example.jdkproject.entity.StudyPageVo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudyPageRepository extends JpaRepository<StudyPageVo, Long> {

    @Query("""
            select new com.example.jdkproject.dto.StudyPageSummary(
                p.pageId, p.categoryId, p.title, p.summary, p.tags,
                p.viewCount, p.published, p.createdAt, p.updatedAt
            )
            from StudyPageVo p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:admin = true or p.published = true)
            order by p.createdAt desc, p.pageId desc
            """)
    List<StudyPageSummary> findVisible(@Param("categoryId") Long categoryId,
                                       @Param("admin") boolean admin);

    @Query(value = """
            select new com.example.jdkproject.dto.StudyPageSummary(
                p.pageId, p.categoryId, p.title, p.summary, p.tags,
                p.viewCount, p.published, p.createdAt, p.updatedAt
            )
            from StudyPageVo p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:admin = true or p.published = true)
            order by p.createdAt desc, p.pageId desc
            """,
            countQuery = """
            select count(p)
            from StudyPageVo p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:admin = true or p.published = true)
            """)
    Page<StudyPageSummary> findVisiblePage(@Param("categoryId") Long categoryId,
                                           @Param("admin") boolean admin,
                                           Pageable pageable);
}
