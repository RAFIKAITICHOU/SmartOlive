package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.ServiceStatusResponse;
import com.olive.platform.diagnosis.mapper.StatusMapper;
import com.olive.platform.diagnosis.repository.DiagnosisRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DiagnosisSummaryServiceTest {

    @Mock
    private DiagnosisRepository repository;

    @Test
    void shouldReturnServiceStatusWithRecordCount() {
        when(repository.count()).thenReturn(3L);
        DiagnosisSummaryService service = new DiagnosisSummaryService(repository, new StatusMapper());

        ServiceStatusResponse response = service.getServiceStatus("ROLE_ADMIN");

        assertThat(response.service()).isEqualTo("disease-diagnosis-service");
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.totalRecords()).isEqualTo(3L);
        assertThat(response.requestedByRole()).isEqualTo("ROLE_ADMIN");
    }
}
