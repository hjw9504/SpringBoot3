package com.example.jdkproject.repository;

import com.example.jdkproject.entity.BadIpVo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BadIpRepository extends JpaRepository<BadIpVo, String> {
}
