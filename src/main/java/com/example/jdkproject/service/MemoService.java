package com.example.jdkproject.service;

import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.MemoRequest;
import com.example.jdkproject.entity.MemoVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MemoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemoService {
    private final MemoRepository repository;

    @Transactional
    public MemoVo create(String memberId, MemoRequest input) {
        return repository.save(new MemoVo(memberId, input.title(), input.category(), input.body()));
    }

    public List<MemoVo> list(JtiInfo jtiInfo) {

        String memberId = jtiInfo.getMemberId();
        String role = jtiInfo.getRole();
        return role.equalsIgnoreCase("ADMIN") ? repository.findAllByOrderByIdDesc() : repository.findAllByMemberIdOrderByIdDesc(memberId);
    }

    public MemoVo getMemoByMemberId(JtiInfo jtiInfo, long id) {
        return jtiInfo.getRole().equalsIgnoreCase("ADMIN")
                ? this.getById(id) : this.get(jtiInfo.getMemberId(), id);
    }

    private MemoVo getById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    private MemoVo get(String memberId, long id) {
        return repository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    @Transactional
    public MemoVo update(JtiInfo jtiInfo, long id, MemoRequest input) {
        MemoVo memo = jtiInfo.getRole().equalsIgnoreCase("ADMIN")
                ? this.getById(id) : this.get(jtiInfo.getMemberId(), id);
        memo.update(input.title(), input.category(), input.body());
        return memo;
    }

    @Transactional
    public void delete(JtiInfo jtiInfo, long id) {
        MemoVo memo = jtiInfo.getRole().equalsIgnoreCase("ADMIN")
                ? this.getById(id) : this.get(jtiInfo.getMemberId(), id);
        repository.delete(memo);
    }
}
