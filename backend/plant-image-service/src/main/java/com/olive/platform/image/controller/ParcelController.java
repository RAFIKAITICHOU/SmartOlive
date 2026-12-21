package com.olive.platform.image.controller;

import com.olive.platform.image.dto.CreateParcelRequest;
import com.olive.platform.image.dto.ParcelResponse;
import com.olive.platform.image.security.AuthenticatedPrincipal;
import com.olive.platform.image.service.ParcelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/parcels")
@Tag(name = "Parcels", description = "Olive grove parcel management (EF02)")
public class ParcelController {

    private final ParcelService parcelService;

    public ParcelController(ParcelService parcelService) {
        this.parcelService = parcelService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('FARMER', 'ADMIN')")
    @Operation(summary = "Create a new olive parcel owned by the authenticated user")
    public ResponseEntity<ParcelResponse> createParcel(
            @Valid @RequestBody CreateParcelRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(parcelService.createParcel(request, principal));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "List parcels accessible to the authenticated user")
    public ResponseEntity<List<ParcelResponse>> listParcels(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(parcelService.listParcels(principal));
    }

    @GetMapping("/{parcelId}")
    @PreAuthorize("hasAnyRole('FARMER', 'AGRONOMIST', 'ADMIN')")
    @Operation(summary = "Retrieve a parcel by ID (ownership enforced)")
    public ResponseEntity<ParcelResponse> getParcel(
            @PathVariable UUID parcelId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(parcelService.getParcel(parcelId, principal));
    }
}
