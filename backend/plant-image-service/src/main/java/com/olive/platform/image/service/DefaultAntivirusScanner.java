package com.olive.platform.image.service;

import com.olive.platform.image.entity.AntivirusStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

@Service
public class DefaultAntivirusScanner implements AntivirusScanner {

    private static final Logger log = LoggerFactory.getLogger(DefaultAntivirusScanner.class);
    private static final String EICAR_TEST_SIGNATURE =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";

    private final String mode;
    private final String clamAvHost;
    private final int clamAvPort;
    private final int timeoutMs;

    public DefaultAntivirusScanner(
            @Value("${app.antivirus.mode:heuristic}") String mode,
            @Value("${app.antivirus.clamav-host:clamav}") String clamAvHost,
            @Value("${app.antivirus.clamav-port:3310}") int clamAvPort,
            @Value("${app.antivirus.timeout-ms:5000}") int timeoutMs
    ) {
        this.mode = mode;
        this.clamAvHost = clamAvHost;
        this.clamAvPort = clamAvPort;
        this.timeoutMs = timeoutMs;
    }

    @Override
    public AntivirusStatus scan(byte[] content) {
        if (content == null || content.length == 0) {
            return AntivirusStatus.CLEAN;
        }
        String asciiView = new String(content, StandardCharsets.ISO_8859_1);
        if (asciiView.contains(EICAR_TEST_SIGNATURE)) {
            log.warn("Detected EICAR antivirus test signature in uploaded payload");
            return AntivirusStatus.INFECTED;
        }
        if ("clamav".equalsIgnoreCase(mode)) {
            return scanWithClamAv(content);
        }
        return AntivirusStatus.CLEAN;
    }

    private AntivirusStatus scanWithClamAv(byte[] content) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(clamAvHost, clamAvPort), timeoutMs);
            socket.setSoTimeout(timeoutMs);

            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));

            int chunkSize = 8192;
            for (int offset = 0; offset < content.length; offset += chunkSize) {
                int len = Math.min(chunkSize, content.length - offset);
                out.writeInt(len);
                out.write(content, offset, len);
            }
            out.writeInt(0);
            out.flush();

            InputStream in = socket.getInputStream();
            String response = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
            if (response.contains("FOUND")) {
                log.warn("ClamAV flagged uploaded file: {}", response);
                return AntivirusStatus.INFECTED;
            }
            if (response.contains("OK")) {
                return AntivirusStatus.CLEAN;
            }
            log.error("Unexpected ClamAV response: {}", response);
            return AntivirusStatus.SCAN_ERROR;
        } catch (Exception ex) {
            log.error("ClamAV scan failed ({}:{}): {}", clamAvHost, clamAvPort, ex.getMessage());
            return AntivirusStatus.SCAN_ERROR;
        }
    }
}
