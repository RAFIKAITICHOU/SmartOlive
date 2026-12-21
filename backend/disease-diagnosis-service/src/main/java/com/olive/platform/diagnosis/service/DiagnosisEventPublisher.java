package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DiagnosisRequestedEvent;
import com.olive.platform.diagnosis.dto.DiagnosisResultEvent;
import com.olive.platform.diagnosis.entity.Diagnosis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class DiagnosisEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DiagnosisEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String requestedRoutingKey;
    private final String completedRoutingKey;
    private final String failedRoutingKey;

    public DiagnosisEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:olive.events}") String exchange,
            @Value("${app.rabbitmq.routing-keys.diagnosis-requested:diagnosis.requested}") String requestedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.diagnosis-completed:diagnosis.completed}") String completedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.diagnosis-failed:diagnosis.failed}") String failedRoutingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.requestedRoutingKey = requestedRoutingKey;
        this.completedRoutingKey = completedRoutingKey;
        this.failedRoutingKey = failedRoutingKey;
    }

    public void publishDiagnosisRequested(Diagnosis diagnosis) {
        DiagnosisRequestedEvent event = new DiagnosisRequestedEvent(
                UUID.randomUUID().toString(),
                diagnosis.getCorrelationId(),
                "diagnosis.requested",
                "1.0",
                Instant.now(),
                diagnosis.getId(),
                diagnosis.getImageId(),
                diagnosis.getParcelId(),
                diagnosis.getOwnerId(),
                diagnosis.getObjectKey(),
                diagnosis.getOrganType()
        );
        rabbitTemplate.convertAndSend(exchange, requestedRoutingKey, event);
        log.info("Published diagnosis.requested eventId={} diagnosisId={}", event.eventId(), diagnosis.getId());
    }

    public void publishDiagnosisCompleted(Diagnosis diagnosis) {
        DiagnosisResultEvent event = buildResultEvent(diagnosis, "diagnosis.completed");
        rabbitTemplate.convertAndSend(exchange, completedRoutingKey, event);
        log.info("Published diagnosis.completed diagnosisId={} status={}", diagnosis.getId(), diagnosis.getStatus());
    }

    public void publishDiagnosisFailed(Diagnosis diagnosis) {
        DiagnosisResultEvent event = buildResultEvent(diagnosis, "diagnosis.failed");
        rabbitTemplate.convertAndSend(exchange, failedRoutingKey, event);
        log.warn("Published diagnosis.failed diagnosisId={} error={}", diagnosis.getId(), diagnosis.getErrorMessage());
    }

    private DiagnosisResultEvent buildResultEvent(Diagnosis diagnosis, String type) {
        return new DiagnosisResultEvent(
                UUID.randomUUID().toString(),
                diagnosis.getCorrelationId(),
                type,
                "1.0",
                Instant.now(),
                diagnosis.getId(),
                diagnosis.getImageId(),
                diagnosis.getParcelId(),
                diagnosis.getOwnerId(),
                diagnosis.getStatus().name(),
                diagnosis.getPrimaryDisease(),
                diagnosis.getCalibratedConfidence(),
                diagnosis.getModelVersion(),
                diagnosis.getErrorMessage()
        );
    }
}
