package com.olive.platform.image.service;

import com.olive.platform.image.dto.ServiceStatusResponse;
import com.olive.platform.image.mapper.StatusMapper;
import com.olive.platform.image.repository.PlantImageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlantImageSummaryService {

    private final PlantImageRepository repository;
    private final StatusMapper statusMapper;

    public PlantImageSummaryService(PlantImageRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("plant-image-service", count, callerRole);
    }
}
