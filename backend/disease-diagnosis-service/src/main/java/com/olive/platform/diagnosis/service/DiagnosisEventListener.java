package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.dto.DiagnosisRequestedEvent;
import com.olive.platform.diagnosis.dto.ImageUploadedEvent;
import com.olive.platform.diagnosis.dto.ReviewConfirmedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class DiagnosisEventListener {

    private final DiagnosisOrchestratorService orchestratorService;

    public DiagnosisEventListener(DiagnosisOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @RabbitListener(queues = "${app.rabbitmq.image-uploaded-queue:diagnosis.image.uploaded.queue}")
    public void onImageUploaded(ImageUploadedEvent event) {
        orchestratorService.handleImageUploaded(event);
    }

    @RabbitListener(queues = "${app.rabbitmq.diagnosis-requested-queue:diagnosis.requested.queue}")
    public void onDiagnosisRequested(DiagnosisRequestedEvent event) {
        orchestratorService.processDiagnosisRequest(event);
    }

    @RabbitListener(queues = "${app.rabbitmq.review-confirmed-queue:diagnosis.review.confirmed.queue}")
    public void onReviewConfirmed(ReviewConfirmedEvent event) {
        orchestratorService.handleReviewConfirmed(event);
    }
}
