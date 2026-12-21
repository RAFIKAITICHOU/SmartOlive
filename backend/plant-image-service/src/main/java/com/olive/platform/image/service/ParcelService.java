package com.olive.platform.image.service;

import com.olive.platform.image.dto.CreateParcelRequest;
import com.olive.platform.image.dto.ParcelResponse;
import com.olive.platform.image.entity.Parcel;
import com.olive.platform.image.exception.ForbiddenResourceException;
import com.olive.platform.image.exception.ResourceNotFoundException;
import com.olive.platform.image.mapper.ParcelMapper;
import com.olive.platform.image.repository.ParcelRepository;
import com.olive.platform.image.security.AuthenticatedPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ParcelService {

    private final ParcelRepository parcelRepository;
    private final ParcelMapper parcelMapper;

    public ParcelService(ParcelRepository parcelRepository, ParcelMapper parcelMapper) {
        this.parcelRepository = parcelRepository;
        this.parcelMapper = parcelMapper;
    }

    @Transactional
    public ParcelResponse createParcel(CreateParcelRequest request, AuthenticatedPrincipal principal) {
        Parcel parcel = new Parcel(
                principal.userId(),
                request.name().trim(),
                request.region() != null ? request.region().trim() : null,
                request.oliveVariety() != null ? request.oliveVariety().trim() : null,
                request.areaHectares()
        );
        return parcelMapper.toResponse(parcelRepository.save(parcel));
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> listParcels(AuthenticatedPrincipal principal) {
        List<Parcel> parcels = isPrivileged(principal)
                ? parcelRepository.findAll()
                : parcelRepository.findByOwnerIdOrderByCreatedAtDesc(principal.userId());
        return parcels.stream().map(parcelMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ParcelResponse getParcel(UUID parcelId, AuthenticatedPrincipal principal) {
        Parcel parcel = getAuthorizedParcelEntity(parcelId, principal);
        return parcelMapper.toResponse(parcel);
    }

    @Transactional(readOnly = true)
    public Parcel getAuthorizedParcelEntity(UUID parcelId, AuthenticatedPrincipal principal) {
        Parcel parcel = parcelRepository.findById(parcelId)
                .orElseThrow(() -> new ResourceNotFoundException("Parcel not found: " + parcelId));
        if (!isPrivileged(principal) && !parcel.getOwnerId().equals(principal.userId())) {
            throw new ForbiddenResourceException("You do not have access to this parcel");
        }
        return parcel;
    }

    private boolean isPrivileged(AuthenticatedPrincipal principal) {
        return "ROLE_ADMIN".equals(principal.role()) || "ROLE_AGRONOMIST".equals(principal.role());
    }
}
