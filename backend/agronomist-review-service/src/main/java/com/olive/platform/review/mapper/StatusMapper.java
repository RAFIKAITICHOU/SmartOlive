package com.olive.platform.review.mapper;

import com.olive.platform.review.dto.ServiceStatusResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class StatusMapper {

    public ServiceStatusResponse toStatusResponse(String serviceName, long totalRecords, String role) {
        return new ServiceStatusResponse(serviceName, "UP", totalRecords, role, Instant.now());
    }
}
