package com.olive.platform.dataset.controller;

import com.olive.platform.dataset.dto.AnnotatedSampleResponse;
import com.olive.platform.dataset.dto.ServiceStatusResponse;
import com.olive.platform.dataset.security.AuthenticatedPrincipal;
import com.olive.platform.dataset.service.AnnotatedSampleSummaryService;
import com.olive.platform.dataset.service.DatasetSampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dataset")
@PreAuthorize("hasAnyRole('AGRONOMIST', 'ADMIN')")
@Tag(name = "Dataset Service", description = "Curated storage and export of agronomist-corrected annotations (EF13)")
public class AnnotatedSampleController {

    private final AnnotatedSampleSummaryService summaryService;
    private final DatasetSampleService datasetSampleService;

    public AnnotatedSampleController(
            AnnotatedSampleSummaryService summaryService,
            DatasetSampleService datasetSampleService
    ) {
        this.summaryService = summaryService;
        this.datasetSampleService = datasetSampleService;
    }

    @GetMapping("/status")
    @Operation(summary = "Verify authenticated access and persistence status for dataset-service")
    public ResponseEntity<ServiceStatusResponse> status(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.ok(summaryService.getServiceStatus(principal.role()));
    }

    @GetMapping("/samples")
    @Operation(summary = "List curated annotations produced by agronomist corrections")
    public ResponseEntity<List<AnnotatedSampleResponse>> listSamples(
            @RequestParam(value = "label", required = false) String label
    ) {
        return ResponseEntity.ok(datasetSampleService.listSamples(label));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export curated annotations as CSV for future model retraining")
    public ResponseEntity<String> exportCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"olive-curated-dataset.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(datasetSampleService.exportAsCsv());
    }
}
