package com.example.jdkproject.service;

import com.example.jdkproject.dto.BadIpRequest;
import com.example.jdkproject.entity.BadIpVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.exception.ErrorStatus;
import com.example.jdkproject.repository.BadIpRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BadIpService {

    private final BadIpRepository repository;
    private final Set<String> blockedIps = ConcurrentHashMap.newKeySet();

    @PostConstruct
    public void loadBlockedIps() {
        blockedIps.clear();
        repository.findAll().forEach(v -> blockedIps.add(v.getIp()));
    }

    public boolean isBlocked(String ip) {
        return blockedIps.contains(ip);
    }

    @Transactional
    public BadIpVo register(BadIpRequest input) {
        if (repository.existsById(input.ip())) {
            throw new CommonErrorException(ErrorStatus.ALREADY_EXIST);
        }
        BadIpVo badIp = new BadIpVo(input.ip(), input.memo());
        blockedIps.add(input.ip());
        return repository.save(badIp);
    }

    @Transactional
    public void delete(String ip) {
        if (!repository.existsById(ip)) {
            throw new CommonErrorException(ErrorStatus.NOT_FOUND);
        }
        repository.deleteById(ip);
        blockedIps.remove(ip);
    }
}
