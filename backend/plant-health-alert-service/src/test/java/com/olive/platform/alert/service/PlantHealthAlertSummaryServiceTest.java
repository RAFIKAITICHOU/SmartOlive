package com.olive.platform.alert.service;

import com.olive.platform.alert.dto.ServiceStatusResponse;
import com.olive.platform.alert.mapper.StatusMapper;
import com.olive.platform.alert.repository.PlantHealthAlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlantHealthAlertSummaryServiceTest {

    @Mock
    private PlantHealthAlertRepository repository;

    @Test
    void shouldReturnServiceStatusWithRecordCount() {
        when(repository.count()).thenReturn(3L);
        PlantHealthAlertSummaryService service = new PlantHealthAlertSummaryService(repository, new StatusMapper());

        ServiceStatusResponse response = service.getServiceStatus("ROLE_ADMIN");

        assertThat(response.service()).isEqualTo("plant-health-alert-service");
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.totalRecords()).isEqualTo(3L);
        assertThat(response.requestedByRole()).isEqualTo("ROLE_ADMIN");
    }
}
