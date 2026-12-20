package com.example.jdkproject.repository;

import com.example.jdkproject.entity.MemberVo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface MemberRepository extends JpaRepository<MemberVo, Long> {
    Optional<List<MemberVo>> findUserByMemberId(String memberId);

    MemberVo findUserByUserId(String userId);

    @Query("select m from member m where 1=1")
    List<MemberVo> findAllUser();

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update member m set m.recentLoginTime = :recentLoginTime where m.memberId = :memberId")
    int updateLastLoginTime(String memberId, String recentLoginTime);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update member m set m.userPw = :userPw where m.memberId = :memberId and m.userPw = :previous and m.email = :email")
    int resetUserPassword(String memberId, String previous, String email, String userPw);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update member m set m.nickname = :nickname where m.memberId = :memberId")
    int updateNickName(String memberId, String nickname);
}
