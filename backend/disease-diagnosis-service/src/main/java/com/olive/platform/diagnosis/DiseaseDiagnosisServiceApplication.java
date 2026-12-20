package com.olive.platform.diagnosis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class DiseaseDiagnosisServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiseaseDiagnosisServiceApplication.class, args);
    }
}
