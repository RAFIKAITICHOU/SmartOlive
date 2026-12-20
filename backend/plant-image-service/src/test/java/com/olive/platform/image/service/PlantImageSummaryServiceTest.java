package com.olive.platform.image.service;

import com.olive.platform.image.dto.ServiceStatusResponse;
import com.olive.platform.image.mapper.StatusMapper;
import com.olive.platform.image.repository.PlantImageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlantImageSummaryServiceTest {

    @Mock
    private PlantImageRepository repository;

    @Test
    void shouldReturnServiceStatusWithRecordCount() {
        when(repository.count()).thenReturn(3L);
        PlantImageSummaryService service = new PlantImageSummaryService(repository, new StatusMapper());

        ServiceStatusResponse response = service.getServiceStatus("ROLE_ADMIN");

        assertThat(response.service()).isEqualTo("plant-image-service");
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.totalRecords()).isEqualTo(3L);
        assertThat(response.requestedByRole()).isEqualTo("ROLE_ADMIN");
    }
}
