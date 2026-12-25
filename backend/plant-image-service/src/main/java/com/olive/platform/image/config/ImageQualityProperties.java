package com.olive.platform.image.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.image.quality")
public class ImageQualityProperties {

    private long maxSizeBytes = 10_485_760L;
    private int minWidth = 224;
    private int minHeight = 224;
    private int maxWidth = 8000;
    private int maxHeight = 8000;
    private long maxPixels = 25_000_000L;
    private double minBlurVariance = 35.0;
    private double minBrightness = 25.0;
    private double maxBrightness = 235.0;

    public long getMaxSizeBytes() { return maxSizeBytes; }
    public void setMaxSizeBytes(long maxSizeBytes) { this.maxSizeBytes = maxSizeBytes; }
    public int getMinWidth() { return minWidth; }
    public void setMinWidth(int minWidth) { this.minWidth = minWidth; }
    public int getMinHeight() { return minHeight; }
    public void setMinHeight(int minHeight) { this.minHeight = minHeight; }
    public int getMaxWidth() { return maxWidth; }
    public void setMaxWidth(int maxWidth) { this.maxWidth = maxWidth; }
    public int getMaxHeight() { return maxHeight; }
    public void setMaxHeight(int maxHeight) { this.maxHeight = maxHeight; }
    public long getMaxPixels() { return maxPixels; }
    public void setMaxPixels(long maxPixels) { this.maxPixels = maxPixels; }
    public double getMinBlurVariance() { return minBlurVariance; }
    public void setMinBlurVariance(double minBlurVariance) { this.minBlurVariance = minBlurVariance; }
    public double getMinBrightness() { return minBrightness; }
    public void setMinBrightness(double minBrightness) { this.minBrightness = minBrightness; }
    public double getMaxBrightness() { return maxBrightness; }
    public void setMaxBrightness(double maxBrightness) { this.maxBrightness = maxBrightness; }
}
