package com.example.jdkproject.repository;

import com.example.jdkproject.entity.MyProfileVo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MyProfileRepository extends JpaRepository<MyProfileVo, Long> {
    List<MyProfileVo> findAllByOrderByIdDesc();
}
