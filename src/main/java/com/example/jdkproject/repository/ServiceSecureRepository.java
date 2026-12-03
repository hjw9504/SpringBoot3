package com.example.jdkproject.repository;

import com.example.jdkproject.entity.ServiceSecureVo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ServiceSecureRepository extends JpaRepository<ServiceSecureVo, String> {
}
