package com.suiyi.api.locations;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class LocationService {

    private static final ZoneId SERVER_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String DEFAULT_SOURCE = "manual";
    private static final List<String> VALID_SOURCES = List.of("manual", "photo_exif", "app_confirmed");

    private final LocationRepository locationRepository;

    public LocationService() {
        this(new InMemoryLocationRepository());
    }

    @Autowired
    public LocationService(LocationRepository locationRepository) {
        this.locationRepository = locationRepository;
    }

    public synchronized CreateLocationResponse createLocation(
            String authorization,
            String idempotencyKey,
            CreateLocationRequest request
    ) {
        validateLocationRequest(request.name(), request.latitude(), request.longitude(), request.startedAt(), request.endedAt());
        String source = normalizedCreateSource(request.source());

        String userId = currentUserId();
        String idempotencyScope = userId + ":" + idempotencyKey;
        StoredLocation existingLocation = locationRepository.findByIdempotencyScope(idempotencyScope).orElse(null);
        if (existingLocation != null) {
            return toCreateLocationResponse(existingLocation);
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        StoredLocation location = new StoredLocation(
                UUID.randomUUID().toString(),
                userId,
                request.name(),
                request.latitude(),
                request.longitude(),
                request.address(),
                request.placeType(),
                source,
                request.startedAt(),
                request.endedAt(),
                now,
                now,
                null
        );
        locationRepository.saveCreatedLocation(location, idempotencyScope);

        return toCreateLocationResponse(location);
    }

    public LocationListResponse listLocations(
            String authorization,
            String placeType,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String cursor,
            int limit
    ) {
        if (startAt != null && endAt != null && endAt.isBefore(startAt)) {
            throw invalidRequest();
        }

        String userId = currentUserId();
        int safeLimit = Math.max(1, Math.min(limit, 50));
        LocationCursor parsedCursor = parseCursor(cursor);
        List<StoredLocation> locations = locationRepository.findActiveLocationsForUser(
                userId,
                placeType,
                startAt,
                endAt,
                parsedCursor == null ? null : parsedCursor.createdAt,
                parsedCursor == null ? null : parsedCursor.locationId,
                safeLimit + 1
        );
        boolean hasMore = locations.size() > safeLimit;
        List<LocationDetailResponse> items = locations.stream()
                .limit(safeLimit)
                .map(this::toLocationDetailResponse)
                .toList();

        String nextCursor = hasMore ? encodeCursor(locations.get(safeLimit - 1)) : null;
        return new LocationListResponse(items, new LocationPageInfo(nextCursor, hasMore));
    }

    public synchronized UpdateLocationResponse updateLocation(
            String authorization,
            String locationId,
            UpdateLocationRequest request
    ) {
        if (request == null) {
            throw invalidRequest();
        }

        validateLocationRequest(
                request.name(),
                request.latitude(),
                request.longitude(),
                request.startedAt(),
                request.endedAt(),
                false
        );

        StoredLocation location = findActiveLocationForCurrentUser(locationId);
        String nextName = request.name() != null ? request.name() : location.name;
        Double nextLatitude = request.latitude() != null ? request.latitude() : location.latitude;
        Double nextLongitude = request.longitude() != null ? request.longitude() : location.longitude;
        String nextAddress = request.address() != null ? request.address() : location.address;
        String nextPlaceType = request.placeType() != null ? request.placeType() : location.placeType;
        String nextSource = request.source() != null ? normalizedUpdateSource(request.source()) : location.source;
        OffsetDateTime nextStartedAt = request.startedAt() != null ? request.startedAt() : location.startedAt;
        OffsetDateTime nextEndedAt = request.endedAt() != null ? request.endedAt() : location.endedAt;
        if (nextStartedAt != null && nextEndedAt != null && nextEndedAt.isBefore(nextStartedAt)) {
            throw invalidRequest();
        }

        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        location.name = nextName;
        location.latitude = nextLatitude;
        location.longitude = nextLongitude;
        location.address = nextAddress;
        location.placeType = nextPlaceType;
        location.source = nextSource;
        location.startedAt = nextStartedAt;
        location.endedAt = nextEndedAt;
        location.updatedAt = now;
        locationRepository.save(location);

        return new UpdateLocationResponse(location.locationId, location.updatedAt);
    }

    public synchronized DeleteLocationResponse deleteLocation(
            String authorization,
            String locationId,
            DeleteLocationRequest request
    ) {
        if (request == null || !Boolean.TRUE.equals(request.confirm())) {
            throw invalidRequest();
        }

        StoredLocation location = findActiveLocationForCurrentUser(locationId);
        OffsetDateTime now = OffsetDateTime.now(SERVER_ZONE);
        location.deletedAt = now;
        location.updatedAt = now;
        locationRepository.save(location);

        return new DeleteLocationResponse(location.locationId, location.deletedAt);
    }

    public void validateActiveLocationsForCurrentUser(List<String> locationIds) {
        if (locationIds == null || locationIds.isEmpty()) {
            return;
        }

        for (String locationId : locationIds) {
            if (locationId == null || locationId.isBlank()) {
                throw invalidRequest();
            }
            findActiveLocationForCurrentUser(locationId);
        }
    }

    private StoredLocation findActiveLocationForCurrentUser(String locationId) {
        StoredLocation location = locationRepository.findActiveByIdForUser(locationId, currentUserId()).orElse(null);
        if (location == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "common.not_found", "资源不存在或已删除");
        }
        return location;
    }

    private void validateLocationRequest(
            String name,
            Double latitude,
            Double longitude,
            OffsetDateTime startedAt,
            OffsetDateTime endedAt
    ) {
        validateLocationRequest(name, latitude, longitude, startedAt, endedAt, true);
    }

    private void validateLocationRequest(
            String name,
            Double latitude,
            Double longitude,
            OffsetDateTime startedAt,
            OffsetDateTime endedAt,
            boolean requireCoordinates
    ) {
        if (name != null && name.isBlank()) {
            throw invalidRequest();
        }
        if (requireCoordinates && (latitude == null || longitude == null)) {
            throw invalidRequest();
        }
        if (latitude != null && (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0)) {
            throw invalidRequest();
        }
        if (longitude != null && (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0)) {
            throw invalidRequest();
        }
        if ((latitude == null) != (longitude == null)) {
            throw invalidRequest();
        }
        if (startedAt != null && endedAt != null && endedAt.isBefore(startedAt)) {
            throw invalidRequest();
        }
    }

    private BusinessException invalidRequest() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "common.invalid_request", "请求参数不合法");
    }

    private String normalizedCreateSource(String source) {
        if (source == null || source.isBlank()) {
            return DEFAULT_SOURCE;
        }
        if (!VALID_SOURCES.contains(source)) {
            throw invalidRequest();
        }
        return source;
    }

    private String normalizedUpdateSource(String source) {
        if (source.isBlank() || !VALID_SOURCES.contains(source)) {
            throw invalidRequest();
        }
        return source;
    }

    private String encodeCursor(StoredLocation location) {
        String rawCursor = location.createdAt + "|" + location.locationId;
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawCursor.getBytes(StandardCharsets.UTF_8));
    }

    private LocationCursor parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String rawCursor = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = rawCursor.split("\\|", 2);
            if (parts.length != 2 || parts[1].isBlank()) {
                throw invalidRequest();
            }
            UUID.fromString(parts[1]);
            return new LocationCursor(OffsetDateTime.parse(parts[0]), parts[1]);
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw invalidRequest();
        }
    }

    private CreateLocationResponse toCreateLocationResponse(StoredLocation location) {
        return new CreateLocationResponse(
                location.locationId,
                location.name,
                location.latitude,
                location.longitude,
                location.address,
                location.placeType,
                location.source,
                location.startedAt,
                location.endedAt,
                location.createdAt
        );
    }

    private LocationDetailResponse toLocationDetailResponse(StoredLocation location) {
        return new LocationDetailResponse(
                location.locationId,
                location.name,
                location.latitude,
                location.longitude,
                location.address,
                location.placeType,
                location.source,
                location.startedAt,
                location.endedAt,
                location.createdAt,
                location.updatedAt
        );
    }

    private String currentUserId() {
        return AuthContext.currentUserRequired().userId();
    }

    private record LocationCursor(
            OffsetDateTime createdAt,
            String locationId
    ) {
    }
}
