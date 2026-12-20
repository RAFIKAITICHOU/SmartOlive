package com.olive.platform.notification.service;

import com.olive.platform.notification.dto.ServiceStatusResponse;
import com.olive.platform.notification.mapper.StatusMapper;
import com.olive.platform.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationSummaryServiceTest {

    @Mock
    private NotificationRepository repository;

    @Test
    void shouldReturnServiceStatusWithRecordCount() {
        when(repository.count()).thenReturn(3L);
        NotificationSummaryService service = new NotificationSummaryService(repository, new StatusMapper());

        ServiceStatusResponse response = service.getServiceStatus("ROLE_ADMIN");

        assertThat(response.service()).isEqualTo("notification-service");
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.totalRecords()).isEqualTo(3L);
        assertThat(response.requestedByRole()).isEqualTo("ROLE_ADMIN");
    }
}
