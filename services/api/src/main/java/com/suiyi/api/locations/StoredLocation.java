package com.suiyi.api.locations;

import java.time.OffsetDateTime;

final class StoredLocation {
    final String locationId;
    final String userId;
    String name;
    Double latitude;
    Double longitude;
    String address;
    String placeType;
    String source;
    OffsetDateTime startedAt;
    OffsetDateTime endedAt;
    final OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
    OffsetDateTime deletedAt;

    StoredLocation(
            String locationId,
            String userId,
            String name,
            Double latitude,
            Double longitude,
            String address,
            String placeType,
            String source,
            OffsetDateTime startedAt,
            OffsetDateTime endedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime deletedAt
    ) {
        this.locationId = locationId;
        this.userId = userId;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address;
        this.placeType = placeType;
        this.source = source;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }
}
