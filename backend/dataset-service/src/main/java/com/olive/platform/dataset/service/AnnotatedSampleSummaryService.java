package com.olive.platform.dataset.service;

import com.olive.platform.dataset.dto.ServiceStatusResponse;
import com.olive.platform.dataset.mapper.StatusMapper;
import com.olive.platform.dataset.repository.AnnotatedSampleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnotatedSampleSummaryService {

    private final AnnotatedSampleRepository repository;
    private final StatusMapper statusMapper;

    public AnnotatedSampleSummaryService(AnnotatedSampleRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("dataset-service", count, callerRole);
    }
}
