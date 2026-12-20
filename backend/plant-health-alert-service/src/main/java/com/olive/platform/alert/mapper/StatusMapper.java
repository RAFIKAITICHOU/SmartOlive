package com.olive.platform.alert.mapper;

import com.olive.platform.alert.dto.ServiceStatusResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class StatusMapper {

    public ServiceStatusResponse toStatusResponse(String serviceName, long totalRecords, String role) {
        return new ServiceStatusResponse(serviceName, "UP", totalRecords, role, Instant.now());
    }
}
