package com.example.jdkproject.service;

import com.example.jdkproject.dto.JtiInfo;
import com.example.jdkproject.dto.StudyPageList;
import com.example.jdkproject.dto.StudyPageRequest;
import com.example.jdkproject.dto.StudyPageSummary;
import com.example.jdkproject.dto.StudyPageUpdateRequest;
import com.example.jdkproject.entity.StudyPageVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.StudyPageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyPageService {
    private static final int MAX_PAGE_SIZE = 100;
    private final StudyPageRepository repository;

    @Transactional
    public StudyPageVo create(JtiInfo user, StudyPageRequest input) {
        if (!isAdmin(user)) {
            throw new CommonErrorException(ErrorStatus.FORBIDDEN);
        }
        return repository.save(new StudyPageVo(input));
    }

    public List<StudyPageSummary> list(JtiInfo user, Long categoryId) {
        return repository.findVisible(categoryId, isAdmin(user));
    }

    public StudyPageList page(JtiInfo user, Long categoryId, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE) {
            throw new CommonErrorException(ErrorStatus.WRONG_REQUEST);
        }
        return StudyPageList.from(repository.findVisiblePage(categoryId, isAdmin(user), PageRequest.of(page, size)));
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
                .filter(page -> page.isPublished() || isAdmin(user))
                .orElseThrow(() -> new CommonErrorException(ErrorStatus.NOT_FOUND));
    }

    private boolean isAdmin(JtiInfo user) {
        return user != null && "ADMIN".equalsIgnoreCase(user.getRole());
    }
}
