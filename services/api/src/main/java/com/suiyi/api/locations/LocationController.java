package com.suiyi.api.locations;

import com.suiyi.api.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @PostMapping("/api/v1/app/locations")
    public ApiResponse<CreateLocationResponse> createLocation(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateLocationRequest request
    ) {
        return ApiResponse.success(locationService.createLocation(authorization, idempotencyKey, request));
    }

    @GetMapping("/api/v1/app/locations")
    public ApiResponse<LocationListResponse> listLocations(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) String placeType,
            @RequestParam(required = false) OffsetDateTime startAt,
            @RequestParam(required = false) OffsetDateTime endAt,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ApiResponse.success(locationService.listLocations(authorization, placeType, startAt, endAt, cursor, limit));
    }

    @PatchMapping("/api/v1/app/locations/{locationId}")
    public ApiResponse<UpdateLocationResponse> updateLocation(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String locationId,
            @RequestBody UpdateLocationRequest request
    ) {
        return ApiResponse.success(locationService.updateLocation(authorization, locationId, request));
    }

    @DeleteMapping("/api/v1/app/locations/{locationId}")
    public ApiResponse<DeleteLocationResponse> deleteLocation(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String locationId,
            @RequestBody DeleteLocationRequest request
    ) {
        return ApiResponse.success(locationService.deleteLocation(authorization, locationId, request));
    }
}

record CreateLocationRequest(
        @NotBlank String name,
        @NotNull Double latitude,
        @NotNull Double longitude,
        String address,
        String placeType,
        String source,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt
) {
}

record CreateLocationResponse(
        String locationId,
        String name,
        Double latitude,
        Double longitude,
        String address,
        String placeType,
        String source,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        OffsetDateTime createdAt
) {
}

record LocationListResponse(
        List<LocationDetailResponse> items,
        LocationPageInfo pageInfo
) {
}

record LocationPageInfo(
        String nextCursor,
        boolean hasMore
) {
}

record LocationDetailResponse(
        String locationId,
        String name,
        Double latitude,
        Double longitude,
        String address,
        String placeType,
        String source,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}

record UpdateLocationRequest(
        String name,
        Double latitude,
        Double longitude,
        String address,
        String placeType,
        String source,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt
) {
}

record UpdateLocationResponse(
        String locationId,
        OffsetDateTime updatedAt
) {
}

record DeleteLocationRequest(
        Boolean confirm
) {
}

record DeleteLocationResponse(
        String locationId,
        OffsetDateTime deletedAt
) {
}
