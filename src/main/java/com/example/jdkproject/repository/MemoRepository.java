package com.example.jdkproject.repository;

import com.example.jdkproject.entity.MemoVo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemoRepository extends JpaRepository<MemoVo, Long> {

    List<MemoVo> findAllByOrderByIdDesc();

    List<MemoVo> findAllByMemberIdOrderByIdDesc(String memberId);

    Optional<MemoVo> findById(Long id);

    Optional<MemoVo> findByIdAndMemberId(Long id, String memberId);
}
