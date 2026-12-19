package com.example.jdkproject.repository;

import com.example.jdkproject.entity.MyCareerVo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MyCareerRepository extends JpaRepository<MyCareerVo, Long> {
    List<MyCareerVo> findAllByMemberIdOrderByIdDesc(String memberId);

    List<MyCareerVo> findAllByOrderByIdDesc();

    Optional<MyCareerVo> findByIdAndMemberId(Long id, String memberId);
}
