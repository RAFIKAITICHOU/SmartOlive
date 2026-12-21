package com.olive.platform.image.mapper;

import com.olive.platform.image.dto.PlantImageResponse;
import com.olive.platform.image.entity.PlantImage;
import org.springframework.stereotype.Component;

@Component
public class PlantImageMapper {

    public PlantImageResponse toResponse(PlantImage image) {
        return new PlantImageResponse(
                image.getId(),
                image.getParcelId(),
                image.getOwnerId(),
                image.getOrganType(),
                image.getObjectKey(),
                image.getMimeType(),
                image.getFileSizeBytes(),
                image.getWidth(),
                image.getHeight(),
                image.getBlurScore(),
                image.getBrightnessScore(),
                image.getAntivirusStatus(),
                image.getQualityStatus(),
                image.getQualityScore(),
                image.getRejectionReason(),
                image.getCapturedAt()
        );
    }
}
