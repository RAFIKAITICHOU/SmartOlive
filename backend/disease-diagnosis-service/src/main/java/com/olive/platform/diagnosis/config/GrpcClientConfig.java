package com.olive.platform.diagnosis.config;

import com.olive.platform.diagnosis.grpc.v1.DiseaseInferenceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class GrpcClientConfig {

    private ManagedChannel channel;

    @Bean
    public ManagedChannel aiWorkerChannel(
            @Value("${app.grpc.worker-host:localhost}") String host,
            @Value("${app.grpc.worker-port:50051}") int port,
            @Value("${app.grpc.max-inbound-message-bytes:4194304}") int maxInboundMessageBytes
    ) {
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .maxInboundMessageSize(maxInboundMessageBytes)
                .usePlaintext()
                .build();
        return this.channel;
    }

    @Bean
    public DiseaseInferenceGrpc.DiseaseInferenceBlockingStub diseaseInferenceBlockingStub(ManagedChannel aiWorkerChannel) {
        return DiseaseInferenceGrpc.newBlockingStub(aiWorkerChannel);
    }

    @PreDestroy
    public void shutdownChannel() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
            try {
                if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
                    channel.shutdownNow();
                }
            } catch (InterruptedException ex) {
                channel.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
