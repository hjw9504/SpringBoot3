package com.example.jdkproject.service;

import com.example.jdkproject.dto.JtiInfo;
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

    private void checkAdmin(JtiInfo jtiInfo) {
        if (!jtiInfo.getRole().equalsIgnoreCase("ADMIN")) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
    }

    @Transactional
    public MyCareerVo create(JtiInfo jtiInfo, MyCareerRequest input) {
        checkAdmin(jtiInfo);
        return repository.save(new MyCareerVo(jtiInfo.getMemberId(), input.title(), input.status(), input.link(), input.memo(), input.endDate()));
    }

    public List<MyCareerVo> list(JtiInfo jtiInfo) {
        checkAdmin(jtiInfo);
        return repository.findAllByOrderByIdDesc();
    }

    public MyCareerVo get(JtiInfo jtiInfo, long id) {
        checkAdmin(jtiInfo);
        return repository.findById(id)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    @Transactional
    public MyCareerVo update(JtiInfo jtiInfo, long id, MyCareerRequest input) {
        MyCareerVo career = get(jtiInfo, id);
        career.update(input.title(), input.status(), input.link(), input.memo(), input.endDate());
        return career;
    }

    @Transactional
    public void delete(JtiInfo jtiInfo, long id) {
        repository.delete(get(jtiInfo, id));
    }
}
