package com.olive.platform.review.service;

import com.olive.platform.review.dto.ServiceStatusResponse;
import com.olive.platform.review.mapper.StatusMapper;
import com.olive.platform.review.repository.AgronomistReviewRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgronomistReviewSummaryServiceTest {

    @Mock
    private AgronomistReviewRepository repository;

    @Test
    void shouldReturnServiceStatusWithRecordCount() {
        when(repository.count()).thenReturn(3L);
        AgronomistReviewSummaryService service = new AgronomistReviewSummaryService(repository, new StatusMapper());

        ServiceStatusResponse response = service.getServiceStatus("ROLE_ADMIN");

        assertThat(response.service()).isEqualTo("agronomist-review-service");
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.totalRecords()).isEqualTo(3L);
        assertThat(response.requestedByRole()).isEqualTo("ROLE_ADMIN");
    }
}
