package com.olive.platform.diagnosis.service;

import com.olive.platform.diagnosis.grpc.v1.Detection;
import com.olive.platform.diagnosis.grpc.v1.DiagnosisResponse;
import com.olive.platform.diagnosis.grpc.v1.DiseaseInferenceGrpc;
import com.olive.platform.diagnosis.grpc.v1.ImageRequest;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GrpcInferenceWorkerClientContractTest {

    private Server server;
    private ManagedChannel channel;
    private GrpcInferenceWorkerClient client;

    @BeforeEach
    void setUp() throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(new DiseaseInferenceGrpc.DiseaseInferenceImplBase() {
                    @Override
                    public void analyzeImage(ImageRequest request, StreamObserver<DiagnosisResponse> responseObserver) {
                        DiagnosisResponse reply = DiagnosisResponse.newBuilder()
                                .setImageId(request.getImageId())
                                .setPrimaryDisease("peacock_spot")
                                .setCalibratedConfidence(0.81f)
                                .setCalibrated(true)
                                .setModelVersion("yolo11n-olive-960px-v1.0")
                                .setStatus("COMPLETED")
                                .setInferenceTimeMs(29L)
                                .addDetections(Detection.newBuilder()
                                        .setDisease("peacock_spot")
                                        .setConfidence(0.85f)
                                        .setCalibratedConfidence(0.81f)
                                        .addAllBoundingBox(List.of(0.1f, 0.2f, 0.7f, 0.8f))
                                        .build())
                                .build();
                        responseObserver.onNext(reply);
                        responseObserver.onCompleted();
                    }
                })
                .build()
                .start();

        channel = InProcessChannelBuilder.forName(serverName).directExecutor().build();
        client = new GrpcInferenceWorkerClient(DiseaseInferenceGrpc.newBlockingStub(channel), 5000L);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
        server.shutdownNow();
    }

    @Test
    void shouldSerializeRequestAndDeserializeProtobufDiagnosisResponse() {
        UUID imageId = UUID.randomUUID();

        InferenceWorkerGateway.InferenceOutcome outcome = client.analyzeImage(
                imageId,
                "parcels/p1/" + imageId + ".png",
                "LEAF",
                "corr-grpc-1"
        );

        assertThat(outcome.status()).isEqualTo("COMPLETED");
        assertThat(outcome.primaryDisease()).isEqualTo("peacock_spot");
        assertThat(outcome.calibratedConfidence()).isBetween(0.80, 0.82);
        assertThat(outcome.modelVersion()).isEqualTo("yolo11n-olive-960px-v1.0");
        assertThat(outcome.detections()).hasSize(1);
        assertThat(outcome.detections().get(0).boundingBox()).hasSize(4);
    }
}
