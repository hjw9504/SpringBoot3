package com.example.jdkproject.service;

import com.example.jdkproject.dto.MyCareerRequest;
import com.example.jdkproject.entity.MyCareerVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MyCareerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyCareerService {
    private final MyCareerRepository repository;

    @Transactional
    public MyCareerVo create(String memberId, MyCareerRequest input) {
        return repository.save(new MyCareerVo(memberId, input.title(), input.status(), input.link(), input.memo(), input.endDate()));
    }

    public List<MyCareerVo> list(String memberId) {
        return repository.findAllByMemberIdOrderByIdDesc(memberId);
    }

    public MyCareerVo get(String memberId, long id) {
        return repository.findByIdAndMemberId(id, memberId)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    @Transactional
    public MyCareerVo update(String memberId, long id, MyCareerRequest input) {
        MyCareerVo career = get(memberId, id);
        career.update(input.title(), input.status(), input.link(), input.memo(), input.endDate());
        return career;
    }

    @Transactional
    public void delete(String memberId, long id) {
        repository.delete(get(memberId, id));
    }
}
