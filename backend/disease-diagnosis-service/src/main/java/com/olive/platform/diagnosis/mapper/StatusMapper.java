package com.olive.platform.diagnosis.mapper;

import com.olive.platform.diagnosis.dto.ServiceStatusResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class StatusMapper {

    public ServiceStatusResponse toStatusResponse(String serviceName, long totalRecords, String role) {
        return new ServiceStatusResponse(serviceName, "UP", totalRecords, role, Instant.now());
    }
}
