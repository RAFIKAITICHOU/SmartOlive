package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.entity.Diagnosis;
import com.olive.platform.diagnosis.entity.DiagnosisStatus;
import com.olive.platform.diagnosis.exception.InvalidDiagnosisStateException;
import com.olive.platform.diagnosis.grpc.v1.Detection;
import com.olive.platform.diagnosis.grpc.v1.DiagnosisResponse;
import com.olive.platform.diagnosis.grpc.v1.DiseaseInferenceGrpc;
import com.olive.platform.diagnosis.grpc.v1.ImageRequest;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests RM10 diagnosis state machine transitions and TC24 gRPC response validation.
 */
class DiagnosisSecurityAndStateTest {

    @Test
    void rm10_shouldRejectIllegalDiagnosisStateTransitions() {
        Diagnosis diag = new Diagnosis(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "parcels/p1/img.png", "LEAF", null, "corr-1"
        );
        assertEquals(DiagnosisStatus.PENDING, diag.getStatus());

        // Cannot confirm directly from PENDING
        assertThrows(InvalidDiagnosisStateException.class, () -> diag.markConfirmed("peacock_spot"));

        // Cannot complete directly from PENDING without PROCESSING
        assertThrows(InvalidDiagnosisStateException.class,
                () -> diag.markCompleted("peacock_spot", 0.9, true, "[]", "v1", 20L));

        // Legal transitions: PENDING -> PROCESSING -> COMPLETED -> CONFIRMED
        diag.markProcessing();
        diag.markCompleted("peacock_spot", 0.9, true, "[]", "v1", 20L);
        diag.markConfirmed("peacock_spot");
        assertEquals(DiagnosisStatus.CONFIRMED, diag.getStatus());

        // Cannot revert CONFIRMED back to PROCESSING or FAILED
        assertThrows(InvalidDiagnosisStateException.class, diag::markProcessing);
        assertThrows(InvalidDiagnosisStateException.class, () -> diag.markFailed("err", "v1"));
    }

    @Test
    void tc24_shouldRejectTamperedGrpcResponsesAndUnsafeObjectKeys() throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        Server server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(new DiseaseInferenceGrpc.DiseaseInferenceImplBase() {
                    @Override
                    public void analyzeImage(ImageRequest request, StreamObserver<DiagnosisResponse> observer) {
                        observer.onNext(DiagnosisResponse.newBuilder()
                                .setImageId(request.getImageId())
                                .setStatus("COMPLETED")
                                .setPrimaryDisease("malicious_unknown_class")
                                .setCalibratedConfidence(1.75f)
                                .setModelVersion("tampered")
                                .addDetections(Detection.newBuilder()
                                        .setDisease("malicious_unknown_class")
                                        .setConfidence(1.75f)
                                        .setCalibratedConfidence(1.75f)
                                        .addAllBoundingBox(List.of(0.9f, 0.2f, 0.1f, 0.8f))
                                        .build())
                                .build());
                        observer.onCompleted();
                    }
                })
                .build()
                .start();
        ManagedChannel channel = InProcessChannelBuilder.forName(serverName).directExecutor().build();
        try {
            GrpcInferenceWorkerClient client = new GrpcInferenceWorkerClient(
                    DiseaseInferenceGrpc.newBlockingStub(channel), 5000L, "test-token");

            // Path traversal object key rejected before gRPC call
            assertThrows(IllegalArgumentException.class,
                    () -> client.analyzeImage(UUID.randomUUID(), "../etc/passwd", "LEAF", "c1"));

            // Unrecognized disease class / invalid confidence > 1.0 rejected
            assertThrows(IllegalArgumentException.class,
                    () -> client.analyzeImage(UUID.randomUUID(), "parcels/p1/img.png", "LEAF", "c2"));
        } finally {
            channel.shutdownNow();
            server.shutdownNow();
        }
    }
}
