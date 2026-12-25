package com.olive.platform.dataset.service;

import com.olive.platform.dataset.entity.AnnotatedSample;
import com.olive.platform.dataset.mapper.AnnotatedSampleMapper;
import com.olive.platform.dataset.repository.AnnotatedSampleRepository;
import com.olive.platform.dataset.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatasetCsvSecurityTest {

    @Test
    void shouldNeutralizeCsvFormulaInjectionPayloads() {
        AnnotatedSampleRepository sampleRepo = mock(AnnotatedSampleRepository.class);
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        DatasetSampleService service = new DatasetSampleService(sampleRepo, processedRepo, new AnnotatedSampleMapper());

        AnnotatedSample sample = new AnnotatedSample(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "=CMD|' /C calc'!A0",
                "+SUM(1,2)",
                "@malicious"
        );
        when(sampleRepo.findAllByOrderByValidatedAtDesc()).thenReturn(List.of(sample));

        String csv = service.exportAsCsv();
        assertTrue(csv.contains("'=CMD|' /C calc'!A0"));
        assertTrue(csv.contains("\"'+SUM(1,2)\""));
        assertTrue(csv.contains("'@malicious"));
        assertFalse(csv.contains(",=CMD"));
    }
}
