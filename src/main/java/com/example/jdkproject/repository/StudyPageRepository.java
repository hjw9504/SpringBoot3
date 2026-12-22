package com.example.jdkproject.repository;

import com.example.jdkproject.entity.StudyPageVo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudyPageRepository extends JpaRepository<StudyPageVo, Long> {
    @Query("""
            select p from StudyPageVo p
            where (:categoryId is null or p.categoryId = :categoryId)
              and (:admin = true or p.published = true)
            order by p.createdAt desc, p.pageId desc
            """)
    List<StudyPageVo> findVisible(@Param("categoryId") Long categoryId, @Param("admin") boolean admin);
}
