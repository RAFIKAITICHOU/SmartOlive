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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Security hardening tests for plant-image-service covering TC11-TC16, EXIF stripping and pixel bombs.
 */
class ImageSecurityHardeningTest {

    private ImageQualityProperties properties;
    private ImageQualityService qualityService;

    @BeforeEach
    void setUp() {
        properties = new ImageQualityProperties();
        DefaultAntivirusScanner scanner = new DefaultAntivirusScanner("heuristic", "localhost", 3310, 1000);
        qualityService = new ImageQualityService(properties, scanner);
    }

    @Test
    void tc11_and_exifMetadataStrippedOnSanitize() throws Exception {
        byte[] sharpPng = createSharpImage("png", 320, 320);
        // Append trailing EXIF/comment-like bytes after IEND to verify re-encoding strips trailing data
        ByteArrayOutputStream withTrailing = new ByteArrayOutputStream();
        withTrailing.write(sharpPng);
        byte[] marker = "SECRET_GPS_EXIF_LAT_31.6295_LON_-7.9811".getBytes(StandardCharsets.UTF_8);
        withTrailing.write(marker);

        byte[] dirty = withTrailing.toByteArray();
        ImageQualityReport report = qualityService.inspect(dirty);
        assertEquals(ImageQualityStatus.VALID, report.status());

        byte[] sanitized = qualityService.stripMetadataAndSanitize(dirty, report.detectedMimeType());
        assertNotNull(sanitized);
        assertEquals("image/png", qualityService.detectRealMimeType(sanitized));
        String sanitizedAscii = new String(sanitized, StandardCharsets.ISO_8859_1);
        assertFalse(sanitizedAscii.contains("SECRET_GPS_EXIF"));
    }

    @Test
    void tc12_shouldRejectExecutableRenamedAsJpg() {
        byte[] peExecutable = new byte[]{'M', 'Z', 0x50, 0x00, 0x02, 0x00, 0x00, 0x00, 0x04, 0x00};
        ImageQualityReport report = qualityService.inspect(peExecutable);

        assertEquals(ImageQualityStatus.INVALID_IMAGE, report.status());
        assertTrue(report.rejectionReason().toLowerCase().contains("unsupported"));
    }

    @Test
    void tc13_shouldRejectOversizedFileExceeding10Mb() {
        properties.setMaxSizeBytes(1024);
        byte[] big = new byte[2048];
        ImageQualityReport report = qualityService.inspect(big);

        assertEquals(ImageQualityStatus.INVALID_IMAGE, report.status());
        assertTrue(report.rejectionReason().toLowerCase().contains("exceeds limit"));
    }

    @Test
    void tc14_shouldRejectCorruptedJpegPayload() {
        byte[] corruptedJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x11, 0x22};
        ImageQualityReport report = qualityService.inspect(corruptedJpeg);

        assertEquals(ImageQualityStatus.INVALID_IMAGE, report.status());
        assertTrue(report.rejectionReason().toLowerCase().contains("corrupted"));
    }

    @Test
    void tc16_shouldRejectMaliciousEicarPayload() {
        byte[] eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                .getBytes(StandardCharsets.US_ASCII);
        ImageQualityReport report = qualityService.inspect(eicar);

        assertEquals(ImageQualityStatus.INVALID_IMAGE, report.status());
        assertEquals(AntivirusStatus.INFECTED, report.antivirusStatus());
    }

    @Test
    void shouldRejectPixelBombExceedingMaxPixelsBeforeDecode() throws Exception {
        properties.setMaxPixels(50_000L); // 320x320 = 102,400 pixels > 50,000
        byte[] sharpPng = createSharpImage("png", 320, 320);

        ImageQualityReport report = qualityService.inspect(sharpPng);
        assertEquals(ImageQualityStatus.INVALID_IMAGE, report.status());
        assertTrue(report.rejectionReason().toLowerCase().contains("exceed safe limits"));
    }

    private byte[] createSharpImage(String format, int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        for (int y = 0; y < h; y += 8) {
            for (int x = 0; x < w; x += 8) {
                g.setColor(((x / 8 + y / 8) % 2 == 0) ? new Color(60, 145, 55) : new Color(200, 210, 105));
                g.fillRect(x, y, 8, 8);
            }
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }
}
