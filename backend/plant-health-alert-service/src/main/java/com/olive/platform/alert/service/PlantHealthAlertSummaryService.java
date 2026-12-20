package com.olive.platform.alert.service;

import com.olive.platform.alert.dto.ServiceStatusResponse;
import com.olive.platform.alert.mapper.StatusMapper;
import com.olive.platform.alert.repository.PlantHealthAlertRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlantHealthAlertSummaryService {

    private final PlantHealthAlertRepository repository;
    private final StatusMapper statusMapper;

    public PlantHealthAlertSummaryService(PlantHealthAlertRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("plant-health-alert-service", count, callerRole);
    }
}
