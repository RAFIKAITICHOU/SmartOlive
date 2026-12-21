package com.olive.platform.image.mapper;

import com.olive.platform.image.dto.ParcelResponse;
import com.olive.platform.image.entity.Parcel;
import org.springframework.stereotype.Component;

@Component
public class ParcelMapper {

    public ParcelResponse toResponse(Parcel parcel) {
        return new ParcelResponse(
                parcel.getId(),
                parcel.getOwnerId(),
                parcel.getName(),
                parcel.getRegion(),
                parcel.getOliveVariety(),
                parcel.getAreaHectares(),
                parcel.getCreatedAt()
        );
    }
}
