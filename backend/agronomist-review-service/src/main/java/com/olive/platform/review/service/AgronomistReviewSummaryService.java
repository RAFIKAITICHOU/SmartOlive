package com.olive.platform.review.service;

import com.olive.platform.review.dto.ServiceStatusResponse;
import com.olive.platform.review.mapper.StatusMapper;
import com.olive.platform.review.repository.AgronomistReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgronomistReviewSummaryService {

    private final AgronomistReviewRepository repository;
    private final StatusMapper statusMapper;

    public AgronomistReviewSummaryService(AgronomistReviewRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("agronomist-review-service", count, callerRole);
    }
}
