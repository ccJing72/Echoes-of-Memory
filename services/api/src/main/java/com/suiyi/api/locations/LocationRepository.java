package com.suiyi.api.locations;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

interface LocationRepository {
    Optional<StoredLocation> findById(String locationId);

    default Optional<StoredLocation> findActiveByIdForUser(String locationId, String userId) {
        return findById(locationId)
                .filter(location -> userId.equals(location.userId))
                .filter(LocationRepository::isActive);
    }

    Optional<StoredLocation> findByIdempotencyScope(String idempotencyScope);

    Collection<StoredLocation> findAll();

    default List<StoredLocation> findActiveLocationsForUser(
            String userId,
            String placeType,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            OffsetDateTime cursorCreatedAt,
            String cursorLocationId,
            int limit
    ) {
        return findAll().stream()
                .filter(location -> userId.equals(location.userId))
                .filter(LocationRepository::isActive)
                .filter(location -> placeType == null || placeType.isBlank() || placeType.equals(location.placeType))
                .filter(location -> startAt == null || location.startedAt == null || !location.startedAt.isBefore(startAt))
                .filter(location -> endAt == null || location.endedAt == null || !location.endedAt.isAfter(endAt))
                .sorted(locationOrder())
                .filter(location -> cursorCreatedAt == null || isAfterCursor(location, cursorCreatedAt, cursorLocationId))
                .limit(limit)
                .toList();
    }

    void save(StoredLocation location);

    default void saveCreatedLocation(StoredLocation location, String idempotencyScope) {
        save(location);
        saveIdempotencyMapping(idempotencyScope, location.locationId);
    }

    void saveIdempotencyMapping(String idempotencyScope, String locationId);

    private static boolean isActive(StoredLocation location) {
        return location.deletedAt == null;
    }

    private static Comparator<StoredLocation> locationOrder() {
        return Comparator.comparing((StoredLocation location) -> location.createdAt)
                .thenComparing(location -> location.locationId)
                .reversed();
    }

    private static boolean isAfterCursor(StoredLocation location, OffsetDateTime cursorCreatedAt, String cursorLocationId) {
        int createdAtComparison = location.createdAt.compareTo(cursorCreatedAt);
        if (createdAtComparison != 0) {
            return createdAtComparison < 0;
        }
        return cursorLocationId != null && location.locationId.compareTo(cursorLocationId) < 0;
    }
}
