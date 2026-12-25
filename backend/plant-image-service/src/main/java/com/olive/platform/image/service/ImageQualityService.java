package com.olive.platform.image.service;

import com.olive.platform.image.config.ImageQualityProperties;
import com.olive.platform.image.dto.ImageQualityReport;
import com.olive.platform.image.entity.AntivirusStatus;
import com.olive.platform.image.entity.ImageQualityStatus;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

@Service
public class ImageQualityService {

    private final ImageQualityProperties properties;
    private final AntivirusScanner antivirusScanner;

    public ImageQualityService(ImageQualityProperties properties, AntivirusScanner antivirusScanner) {
        this.properties = properties;
        this.antivirusScanner = antivirusScanner;
    }

    public ImageQualityReport inspect(byte[] content) {
        if (content == null || content.length == 0) {
            return invalid("application/octet-stream", null, null, null, null,
                    AntivirusStatus.CLEAN, "Empty file uploaded");
        }

        if (content.length > properties.getMaxSizeBytes()) {
            return invalid("application/octet-stream", null, null, null, null,
                    AntivirusStatus.CLEAN,
                    "File size exceeds limit of " + properties.getMaxSizeBytes() + " bytes");
        }

        AntivirusStatus avStatus = antivirusScanner.scan(content);
        if (avStatus != AntivirusStatus.CLEAN) {
            String reason = avStatus == AntivirusStatus.INFECTED
                    ? "Malicious content detected by antivirus scanner"
                    : "Antivirus scan could not verify file safety";
            return invalid("application/octet-stream", null, null, null, null, avStatus, reason);
        }

        String detectedMime = detectRealMimeType(content);
        if (detectedMime == null) {
            return invalid("application/octet-stream", null, null, null, null,
                    avStatus, "Unsupported or spoofed image format (only JPEG and PNG are accepted)");
        }

        // Pre-decode header dimension check to prevent image decompression bombs (OWASP API4 / CWE-409)
        int[] headerDims = readImageHeaderDimensions(content);
        if (headerDims == null) {
            return invalid(detectedMime, null, null, null, null,
                    avStatus, "Corrupted or unreadable image header");
        }
        int headerW = headerDims[0];
        int headerH = headerDims[1];
        long totalPixels = (long) headerW * (long) headerH;
        if (headerW > properties.getMaxWidth()
                || headerH > properties.getMaxHeight()
                || totalPixels > properties.getMaxPixels()) {
            return invalid(detectedMime, headerW, headerH, null, null, avStatus,
                    "Image dimensions exceed safe limits (%dx%d, %d pixels; max %dx%d / %d pixels)"
                            .formatted(headerW, headerH, totalPixels,
                                    properties.getMaxWidth(), properties.getMaxHeight(), properties.getMaxPixels()));
        }

        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(content));
        } catch (IOException ex) {
            return invalid(detectedMime, null, null, null, null,
                    avStatus, "Corrupted or unreadable image file");
        }
        if (image == null) {
            return invalid(detectedMime, null, null, null, null,
                    avStatus, "Corrupted or undecodable image payload");
        }

        int width = image.getWidth();
        int height = image.getHeight();
        List<String> failures = new ArrayList<>();

        if (width < properties.getMinWidth() || height < properties.getMinHeight()) {
            failures.add("Resolution too low (%dx%d; minimum %dx%d)"
                    .formatted(width, height, properties.getMinWidth(), properties.getMinHeight()));
        }
        if (width > properties.getMaxWidth() || height > properties.getMaxHeight()) {
            failures.add("Resolution exceeds maximum (%dx%d)".formatted(width, height));
        }

        double[][] gray = toDownsampledGrayscale(image, 256);
        double brightness = computeMeanBrightness(gray);
        double blurVariance = computeLaplacianVariance(gray);

        if (brightness < properties.getMinBrightness()) {
            failures.add(String.format(Locale.ROOT, "Image is underexposed / too dark (brightness=%.1f)", brightness));
        } else if (brightness > properties.getMaxBrightness()) {
            failures.add(String.format(Locale.ROOT, "Image is overexposed / too bright (brightness=%.1f)", brightness));
        }

        if (blurVariance < properties.getMinBlurVariance()) {
            failures.add(String.format(Locale.ROOT, "Image is too blurry (sharpness=%.1f < %.1f)",
                    blurVariance, properties.getMinBlurVariance()));
        }

        double score = computeCompositeScore(blurVariance, brightness, width, height);
        if (!failures.isEmpty()) {
            return new ImageQualityReport(
                    ImageQualityStatus.INVALID_IMAGE,
                    detectedMime,
                    width,
                    height,
                    round2(blurVariance),
                    round2(brightness),
                    avStatus,
                    round2(score),
                    String.join("; ", failures)
            );
        }

        return new ImageQualityReport(
                ImageQualityStatus.VALID,
                detectedMime,
                width,
                height,
                round2(blurVariance),
                round2(brightness),
                avStatus,
                round2(score),
                null
        );
    }

    /**
     * Re-encodes a validated image into a clean RGB JPEG/PNG buffer, stripping all EXIF, GPS,
     * XMP, ICC metadata and trailing polyglot payloads (OWASP File Upload Cheat Sheet).
     */
    public byte[] stripMetadataAndSanitize(byte[] originalBytes, String mimeType) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(originalBytes));
            if (source == null) {
                throw new IllegalArgumentException("Cannot sanitize undecodable image");
            }
            BufferedImage cleanRgb = new BufferedImage(
                    source.getWidth(),
                    source.getHeight(),
                    BufferedImage.TYPE_INT_RGB
            );
            Graphics2D g = cleanRgb.createGraphics();
            try {
                g.drawImage(source, 0, 0, null);
            } finally {
                g.dispose();
            }
            String format = "image/png".equalsIgnoreCase(mimeType) ? "png" : "jpg";
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            if (!ImageIO.write(cleanRgb, format, baos)) {
                throw new IllegalStateException("Failed to re-encode sanitized image as " + format);
            }
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to sanitize image payload: " + ex.getMessage(), ex);
        }
    }

    private int[] readImageHeaderDimensions(byte[] content) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (iis == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0) {
                    return null;
                }
                return new int[]{width, height};
            } finally {
                reader.dispose();
            }
        } catch (Exception ex) {
            return null;
        }
    }

    public String detectRealMimeType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89
                && data[1] == 0x50
                && data[2] == 0x4E
                && data[3] == 0x47
                && data[4] == 0x0D
                && data[5] == 0x0A
                && data[6] == 0x1A
                && data[7] == 0x0A) {
            return "image/png";
        }
        return null;
    }

    private double[][] toDownsampledGrayscale(BufferedImage image, int maxSide) {
        int srcW = image.getWidth();
        int srcH = image.getHeight();
        int step = Math.max(1, Math.max(srcW, srcH) / maxSide);
        int dstW = Math.max(3, srcW / step);
        int dstH = Math.max(3, srcH / step);
        double[][] gray = new double[dstH][dstW];

        for (int y = 0; y < dstH; y++) {
            int sy = Math.min(srcH - 1, y * step);
            for (int x = 0; x < dstW; x++) {
                int sx = Math.min(srcW - 1, x * step);
                int rgb = image.getRGB(sx, sy);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                gray[y][x] = 0.299 * r + 0.587 * g + 0.114 * b;
            }
        }
        return gray;
    }

    private double computeMeanBrightness(double[][] gray) {
        double sum = 0.0;
        int count = 0;
        for (double[] row : gray) {
            for (double v : row) {
                sum += v;
                count++;
            }
        }
        return count == 0 ? 0.0 : sum / count;
    }

    private double computeLaplacianVariance(double[][] gray) {
        int h = gray.length;
        int w = gray[0].length;
        if (h < 3 || w < 3) {
            return 0.0;
        }
        int n = (h - 2) * (w - 2);
        double[] lap = new double[n];
        double sum = 0.0;
        int idx = 0;
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                double val = gray[y - 1][x] + gray[y + 1][x] + gray[y][x - 1] + gray[y][x + 1] - 4.0 * gray[y][x];
                lap[idx++] = val;
                sum += val;
            }
        }
        double mean = sum / n;
        double varSum = 0.0;
        for (double v : lap) {
            double d = v - mean;
            varSum += d * d;
        }
        return varSum / n;
    }

    private double computeCompositeScore(double blurVar, double brightness, int width, int height) {
        double sharpnessScore = Math.min(1.0, blurVar / Math.max(1.0, properties.getMinBlurVariance() * 3.0));
        double exposureDist = Math.abs(brightness - 128.0) / 128.0;
        double exposureScore = Math.max(0.0, 1.0 - exposureDist);
        double resScore = Math.min(1.0, Math.min(width, height) / 640.0);
        return Math.max(0.0, Math.min(1.0, 0.5 * sharpnessScore + 0.3 * exposureScore + 0.2 * resScore));
    }

    private ImageQualityReport invalid(
            String mime,
            Integer w,
            Integer h,
            Double blur,
            Double brightness,
            AntivirusStatus av,
            String reason
    ) {
        return new ImageQualityReport(
                ImageQualityStatus.INVALID_IMAGE, mime, w, h, blur, brightness, av, 0.0, reason
        );
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
