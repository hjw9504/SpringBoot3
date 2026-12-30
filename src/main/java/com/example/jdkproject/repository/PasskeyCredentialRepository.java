package com.example.jdkproject.repository;

import com.example.jdkproject.entity.PasskeyCredentialVo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PasskeyCredentialRepository extends JpaRepository<PasskeyCredentialVo, Long> {
    List<PasskeyCredentialVo> findByMemberId(String memberId);
    Optional<PasskeyCredentialVo> findByCredentialId(String credentialId);
    Optional<PasskeyCredentialVo> findByIdAndMemberId(Long id, String memberId);
}