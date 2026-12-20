package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.ServiceStatusResponse;
import com.olive.platform.diagnosis.mapper.StatusMapper;
import com.olive.platform.diagnosis.repository.DiagnosisRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiagnosisSummaryService {

    private final DiagnosisRepository repository;
    private final StatusMapper statusMapper;

    public DiagnosisSummaryService(DiagnosisRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("disease-diagnosis-service", count, callerRole);
    }
}
