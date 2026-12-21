package com.olive.platform.image.service;

import com.olive.platform.image.dto.ImageUploadedEvent;
import com.olive.platform.image.entity.PlantImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class PlantImageEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PlantImageEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String routingKey;

    public PlantImageEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:olive.events}") String exchange,
            @Value("${app.rabbitmq.image-uploaded-routing-key:image.uploaded}") String routingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    public void publishImageUploaded(PlantImage image, String correlationId) {
        ImageUploadedEvent event = new ImageUploadedEvent(
                UUID.randomUUID().toString(),
                correlationId != null && !correlationId.isBlank() ? correlationId : UUID.randomUUID().toString(),
                "image.uploaded",
                "1.0",
                Instant.now(),
                image.getId(),
                image.getParcelId(),
                image.getOwnerId(),
                image.getObjectKey(),
                image.getOrganType().name(),
                image.getQualityStatus().name(),
                image.getQualityScore()
        );
        rabbitTemplate.convertAndSend(exchange, routingKey, event);
        log.info("Published image.uploaded eventId={} imageId={} correlationId={}",
                event.eventId(), image.getId(), event.correlationId());
    }
}
