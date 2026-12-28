package com.example.jdkproject.service;

import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.dto.StudyPageSummary;
import com.example.jdkproject.dto.StudyPageUpdateRequest;
import com.example.jdkproject.entity.StudyPageVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.StudyPageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyPageService {
    private final StudyPageRepository repository;

    @Transactional
    public StudyPageVo create(JtiInfo user, StudyPageRequest input) {
        if (!isAdmin(user)) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
        return repository.save(new StudyPageVo(input));
    }

    public List<StudyPageSummary> list(JtiInfo user, Long categoryId) {
        return repository.findVisible(categoryId, user != null && isAdmin(user));
    }

    @Transactional
    public StudyPageVo update(JtiInfo user, long pageId, StudyPageUpdateRequest input) {
        if (!isAdmin(user)) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
        StudyPageVo page = repository.findById(pageId)
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
        page.update(input);
        return page;
    }

    public StudyPageVo get(JtiInfo user, long pageId) {
        return repository.findById(pageId)
                .filter(page -> page.isPublished() || (user != null && isAdmin(user)))
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    private boolean isAdmin(JtiInfo user) {
        return "ADMIN".equalsIgnoreCase(user.getRole());
    }
}
