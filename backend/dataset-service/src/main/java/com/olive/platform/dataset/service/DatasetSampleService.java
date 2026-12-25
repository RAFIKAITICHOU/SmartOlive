package com.olive.platform.dataset.service;

import com.olive.platform.dataset.dto.AnnotatedSampleResponse;
import com.olive.platform.dataset.dto.ReviewCorrectedEvent;
import com.olive.platform.dataset.entity.AnnotatedSample;
import com.olive.platform.dataset.entity.ProcessedEvent;
import com.olive.platform.dataset.mapper.AnnotatedSampleMapper;
import com.olive.platform.dataset.repository.AnnotatedSampleRepository;
import com.olive.platform.dataset.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DatasetSampleService {

    private static final Logger log = LoggerFactory.getLogger(DatasetSampleService.class);

    private final AnnotatedSampleRepository sampleRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final AnnotatedSampleMapper sampleMapper;

    public DatasetSampleService(
            AnnotatedSampleRepository sampleRepository,
            ProcessedEventRepository processedEventRepository,
            AnnotatedSampleMapper sampleMapper
    ) {
        this.sampleRepository = sampleRepository;
        this.processedEventRepository = processedEventRepository;
        this.sampleMapper = sampleMapper;
    }

    @RabbitListener(queues = "${app.rabbitmq.review-corrected-queue:dataset.review.corrected.queue}")
    @Transactional
    public void handleReviewCorrected(ReviewCorrectedEvent event) {
        if (event == null || event.eventId() == null) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("Ignoring duplicate review.corrected eventId={}", event.eventId());
            return;
        }

        if (!sampleRepository.existsByReviewId(event.reviewId())) {
            AnnotatedSample sample = new AnnotatedSample(
                    event.imageId(),
                    event.diagnosisId(),
                    event.reviewId(),
                    event.agronomistId(),
                    event.originalPrediction(),
                    event.validatedDisease(),
                    event.modelVersion()
            );
            sampleRepository.save(sample);
            log.info("Stored curated dataset sample reviewId={} correctedLabel={}",
                    event.reviewId(), event.validatedDisease());
        }
        processedEventRepository.save(new ProcessedEvent(event.eventId(), "review.corrected"));
    }

    @Transactional(readOnly = true)
    public List<AnnotatedSampleResponse> listSamples(String labelFilter) {
        List<AnnotatedSample> samples = (labelFilter != null && !labelFilter.isBlank())
                ? sampleRepository.findByCorrectedLabelIgnoreCaseOrderByValidatedAtDesc(labelFilter.trim())
                : sampleRepository.findAllByOrderByValidatedAtDesc();
        return samples.stream().map(sampleMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public String exportAsCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,image_id,diagnosis_id,review_id,agronomist_id,original_prediction,corrected_label,model_version,validated_at\n");
        for (AnnotatedSample s : sampleRepository.findAllByOrderByValidatedAtDesc()) {
            sb.append(s.getId()).append(',')
                    .append(s.getImageId()).append(',')
                    .append(s.getDiagnosisId()).append(',')
                    .append(s.getReviewId()).append(',')
                    .append(s.getAgronomistId()).append(',')
                    .append(csvSafe(s.getOriginalPrediction())).append(',')
                    .append(csvSafe(s.getCorrectedLabel())).append(',')
                    .append(csvSafe(s.getModelVersion())).append(',')
                    .append(s.getValidatedAt())
                    .append('\n');
        }
        return sb.toString();
    }

    private String csvSafe(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value.replace("\r", " ").replace("\n", " ").trim();
        // OWASP CWE-1236: neutralize spreadsheet formula injection characters
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                sanitized = "'" + sanitized;
            }
        }
        if (sanitized.contains(",") || sanitized.contains("\"")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }
}
