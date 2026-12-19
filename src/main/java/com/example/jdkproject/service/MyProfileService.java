package com.example.jdkproject.service;

import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.MyProfileRequest;
import com.example.jdkproject.entity.MyProfileVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.MyProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyProfileService {
    private final MyProfileRepository repository;

    private void checkAdmin(JtiInfo jtiInfo) {
        if (!jtiInfo.getRole().equalsIgnoreCase("ADMIN")) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
    }

    @Transactional
    public MyProfileVo create(JtiInfo jtiInfo, MyProfileRequest input) {
        checkAdmin(jtiInfo);
        return repository.save(new MyProfileVo(jtiInfo.getMemberId(), input.title(), input.status(), input.type(), input.body()));
    }

    public List<MyProfileVo> list(JtiInfo jtiInfo) {
        checkAdmin(jtiInfo);
        return repository.findAllByOrderByIdDesc();
    }

    public MyProfileVo get(JtiInfo jtiInfo, long id) {
        checkAdmin(jtiInfo);
        return repository.findById(id)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    @Transactional
    public MyProfileVo update(JtiInfo jtiInfo, long id, MyProfileRequest input) {
        MyProfileVo profile = get(jtiInfo, id);
        profile.update(input.title(), input.status(), input.type(), input.body());
        return profile;
    }

    @Transactional
    public void delete(JtiInfo jtiInfo, long id) {
        repository.delete(get(jtiInfo, id));
    }
}
