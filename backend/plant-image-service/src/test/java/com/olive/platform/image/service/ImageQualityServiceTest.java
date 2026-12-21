package com.olive.platform.image.service;

import com.olive.platform.image.config.ImageQualityProperties;
import com.olive.platform.image.dto.ImageQualityReport;
import com.olive.platform.image.entity.AntivirusStatus;
import com.olive.platform.image.entity.ImageQualityStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

public class ImageQualityServiceTest {

    private ImageQualityService qualityService;

    @BeforeEach
    void setUp() {
        ImageQualityProperties properties = new ImageQualityProperties();
        DefaultAntivirusScanner scanner = new DefaultAntivirusScanner("heuristic", "localhost", 3310, 1000);
        qualityService = new ImageQualityService(properties, scanner);
    }

    @Test
    void shouldAcceptSharpWellExposedPngImage() throws Exception {
        byte[] sharpPng = createTexturedPng(320, 320);

        ImageQualityReport report = qualityService.inspect(sharpPng);

        assertThat(report.status()).isEqualTo(ImageQualityStatus.VALID);
        assertThat(report.detectedMimeType()).isEqualTo("image/png");
        assertThat(report.width()).isEqualTo(320);
        assertThat(report.height()).isEqualTo(320);
        assertThat(report.antivirusStatus()).isEqualTo(AntivirusStatus.CLEAN);
        assertThat(report.qualityScore()).isGreaterThan(0.5);
        assertThat(report.rejectionReason()).isNull();
    }

    @Test
    void shouldRejectSpoofedNonImagePayload() {
        byte[] fakeJpg = "this is plain text pretending to be an image".getBytes(StandardCharsets.UTF_8);

        ImageQualityReport report = qualityService.inspect(fakeJpg);

        assertThat(report.status()).isEqualTo(ImageQualityStatus.INVALID_IMAGE);
        assertThat(report.rejectionReason()).contains("Unsupported or spoofed image format");
    }

    @Test
    void shouldRejectLowResolutionImage() throws Exception {
        byte[] smallPng = createTexturedPng(100, 100);

        ImageQualityReport report = qualityService.inspect(smallPng);

        assertThat(report.status()).isEqualTo(ImageQualityStatus.INVALID_IMAGE);
        assertThat(report.rejectionReason()).contains("Resolution too low");
    }

    @Test
    void shouldRejectBlurryAndDarkUniformImage() throws Exception {
        BufferedImage darkImage = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = darkImage.createGraphics();
        g.setColor(new Color(5, 5, 5));
        g.fillRect(0, 0, 300, 300);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(darkImage, "png", baos);

        ImageQualityReport report = qualityService.inspect(baos.toByteArray());

        assertThat(report.status()).isEqualTo(ImageQualityStatus.INVALID_IMAGE);
        assertThat(report.rejectionReason()).contains("underexposed").contains("blurry");
    }

    @Test
    void shouldRejectInfectedPayloadMatchingEicarSignature() {
        byte[] eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                .getBytes(StandardCharsets.US_ASCII);

        ImageQualityReport report = qualityService.inspect(eicar);

        assertThat(report.status()).isEqualTo(ImageQualityStatus.INVALID_IMAGE);
        assertThat(report.antivirusStatus()).isEqualTo(AntivirusStatus.INFECTED);
        assertThat(report.rejectionReason()).contains("antivirus");
    }

    public static byte[] createTexturedPng(int width, int height) throws Exception {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean checker = ((x / 8) + (y / 8)) % 2 == 0;
                Color c = checker ? new Color(70, 145, 65) : new Color(185, 195, 110);
                img.setRGB(x, y, c.getRGB());
            }
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }
}
