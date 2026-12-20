package com.olive.platform.notification.service;

import com.olive.platform.notification.dto.ServiceStatusResponse;
import com.olive.platform.notification.mapper.StatusMapper;
import com.olive.platform.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationSummaryService {

    private final NotificationRepository repository;
    private final StatusMapper statusMapper;

    public NotificationSummaryService(NotificationRepository repository, StatusMapper statusMapper) {
        this.repository = repository;
        this.statusMapper = statusMapper;
    }

    @Transactional(readOnly = true)
    public ServiceStatusResponse getServiceStatus(String callerRole) {
        long count = repository.count();
        return statusMapper.toStatusResponse("notification-service", count, callerRole);
    }
}
