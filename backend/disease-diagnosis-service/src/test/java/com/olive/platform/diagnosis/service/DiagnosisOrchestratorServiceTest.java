package com.olive.platform.diagnosis.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.diagnosis.dto.DetectionDto;
import com.olive.platform.diagnosis.dto.DiagnosisRequestedEvent;
import com.olive.platform.diagnosis.entity.Diagnosis;
import com.olive.platform.diagnosis.entity.DiagnosisStatus;
import com.olive.platform.diagnosis.mapper.DiagnosisMapper;
import com.olive.platform.diagnosis.repository.DiagnosisRepository;
import com.olive.platform.diagnosis.repository.KnownImageRepository;
import com.olive.platform.diagnosis.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DiagnosisOrchestratorServiceTest {

    @Mock
    private DiagnosisRepository diagnosisRepository;
    @Mock
    private KnownImageRepository knownImageRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private InferenceWorkerGateway inferenceWorkerGateway;
    @Mock
    private DiagnosisEventPublisher eventPublisher;

    private DiagnosisOrchestratorService orchestratorService;

    @BeforeEach
    void setUp() {
        orchestratorService = new DiagnosisOrchestratorService(
                diagnosisRepository,
                knownImageRepository,
                processedEventRepository,
                inferenceWorkerGateway,
                eventPublisher,
                new DiagnosisMapper(new ObjectMapper()),
                0.45
        );
    }

    @Test
    void shouldCompleteDiagnosisWhenConfidenceExceedsThreshold() {
        Diagnosis diagnosis = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "parcels/p1/img1.png", "LEAF", null, "corr-1");
        DiagnosisRequestedEvent event = requestedEvent(diagnosis);

        when(processedEventRepository.existsById(event.eventId())).thenReturn(false);
        when(diagnosisRepository.findById(diagnosis.getId())).thenReturn(Optional.of(diagnosis));
        when(inferenceWorkerGateway.analyzeImage(any(), any(), any(), any())).thenReturn(
                new InferenceWorkerGateway.InferenceOutcome(
                        "COMPLETED",
                        "peacock_spot",
                        0.84,
                        true,
                        List.of(new DetectionDto("peacock_spot", 0.87, 0.84, List.of(0.1, 0.2, 0.6, 0.7))),
                        "yolo11n-olive-960px-v1.0",
                        "",
                        "",
                        42L
                )
        );

        orchestratorService.processDiagnosisRequest(event);

        assertThat(diagnosis.getStatus()).isEqualTo(DiagnosisStatus.COMPLETED);
        assertThat(diagnosis.getPrimaryDisease()).isEqualTo("peacock_spot");
        assertThat(diagnosis.getModelVersion()).isEqualTo("yolo11n-olive-960px-v1.0");
        assertThat(diagnosis.getProvisionalWarning()).contains("provisoire");
        verify(eventPublisher).publishDiagnosisCompleted(diagnosis);
        verify(eventPublisher, never()).publishDiagnosisFailed(any());
    }

    @Test
    void shouldAbstainWhenConfidenceIsBelowThreshold() {
        Diagnosis diagnosis = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "parcels/p1/img2.png", "LEAF", null, "corr-2");
        DiagnosisRequestedEvent event = requestedEvent(diagnosis);

        when(processedEventRepository.existsById(event.eventId())).thenReturn(false);
        when(diagnosisRepository.findById(diagnosis.getId())).thenReturn(Optional.of(diagnosis));
        when(inferenceWorkerGateway.analyzeImage(any(), any(), any(), any())).thenReturn(
                new InferenceWorkerGateway.InferenceOutcome(
                        "COMPLETED",
                        "psyllid",
                        0.31,
                        false,
                        List.of(new DetectionDto("psyllid", 0.31, 0.31, List.of(0.2, 0.2, 0.5, 0.5))),
                        "yolo11n-olive-960px-v1.0",
                        "",
                        "",
                        38L
                )
        );

        orchestratorService.processDiagnosisRequest(event);

        assertThat(diagnosis.getStatus()).isEqualTo(DiagnosisStatus.ABSTAINED);
        assertThat(diagnosis.getAbstentionReason()).contains("0.45");
        verify(eventPublisher).publishDiagnosisCompleted(diagnosis);
    }

    @Test
    void shouldMarkFailedAndPublishFailureWhenWorkerUnavailable() {
        Diagnosis diagnosis = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "parcels/p1/img3.png", "FRUIT", null, "corr-3");
        DiagnosisRequestedEvent event = requestedEvent(diagnosis);

        when(processedEventRepository.existsById(event.eventId())).thenReturn(false);
        when(diagnosisRepository.findById(diagnosis.getId())).thenReturn(Optional.of(diagnosis));
        when(inferenceWorkerGateway.analyzeImage(any(), any(), any(), any())).thenReturn(
                new InferenceWorkerGateway.InferenceOutcome(
                        "FAILED", null, 0.0, false, List.of(), null, null,
                        "AI inference worker temporarily unavailable", 0L
                )
        );

        orchestratorService.processDiagnosisRequest(event);

        assertThat(diagnosis.getStatus()).isEqualTo(DiagnosisStatus.FAILED);
        assertThat(diagnosis.getErrorMessage()).contains("unavailable");
        verify(eventPublisher).publishDiagnosisFailed(diagnosis);
        verify(eventPublisher, never()).publishDiagnosisCompleted(any());
    }

    @Test
    void shouldIgnoreDuplicateEventIdIdempotently() {
        Diagnosis diagnosis = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "parcels/p1/img4.png", "LEAF", null, "corr-4");
        DiagnosisRequestedEvent event = requestedEvent(diagnosis);

        when(processedEventRepository.existsById(event.eventId())).thenReturn(true);

        orchestratorService.processDiagnosisRequest(event);

        verify(inferenceWorkerGateway, never()).analyzeImage(any(), any(), any(), any());
        verify(diagnosisRepository, never()).save(any());
    }

    private DiagnosisRequestedEvent requestedEvent(Diagnosis d) {
        return new DiagnosisRequestedEvent(
                UUID.randomUUID().toString(),
                d.getCorrelationId(),
                "diagnosis.requested",
                "1.0",
                Instant.now(),
                d.getId(),
                d.getImageId(),
                d.getParcelId(),
                d.getOwnerId(),
                d.getObjectKey(),
                d.getOrganType()
        );
    }
}
