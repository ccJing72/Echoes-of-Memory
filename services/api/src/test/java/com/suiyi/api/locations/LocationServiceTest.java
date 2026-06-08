package com.suiyi.api.locations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.suiyi.api.common.auth.AuthContext;
import com.suiyi.api.common.auth.AuthenticatedUser;
import com.suiyi.api.common.exception.BusinessException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocationServiceTest {

    private final LocationService locationService = new LocationService();

    @BeforeEach
    void setUp() {
        AuthContext.clear();
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void shouldRejectCreateLocationWithoutAuthContext() {
        BusinessException exception = assertThrows(BusinessException.class, () -> locationService.createLocation(
                "Bearer access_test-token",
                "location-create-without-auth-context",
                new CreateLocationRequest("外滩", 31.2397, 121.4998, "上海市黄浦区", "scenic", "manual", null, null)
        ));

        assertEquals("common.unauthorized", exception.code());
    }

    @Test
    void shouldUseAtomicCreateRepositoryMethodForNewLocations() {
        AtomicCreateLocationRepository repository = new AtomicCreateLocationRepository();
        LocationService service = new LocationService(repository);
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        CreateLocationResponse response = service.createLocation(
                "Bearer access_test-token",
                "location-create-atomic",
                new CreateLocationRequest("西湖边", 30.246026, 120.150717, "浙江省杭州市西湖区", "scenic", "manual", null, null)
        );

        assertTrue(repository.atomicCreateCalled);
        assertEquals(response.locationId(), repository.findByIdempotencyScope("user-id:location-create-atomic").orElseThrow().locationId);
    }

    @Test
    void shouldSaveLocationAfterUpdateWhenRepositoryReturnsSnapshots() {
        SnapshotLocationRepository repository = new SnapshotLocationRepository();
        LocationService service = new LocationService(repository);
        OffsetDateTime now = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        repository.save(new StoredLocation(
                "location-id",
                "user-id",
                "更新前",
                30.246026,
                120.150717,
                "浙江省杭州市西湖区",
                "scenic",
                "manual",
                now,
                now.plusHours(1),
                now,
                now,
                null
        ));
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        service.updateLocation(
                "Bearer access_test-token",
                "location-id",
                new UpdateLocationRequest("更新后", null, null, null, null, null, null, null)
        );

        assertEquals("更新后", repository.storedLocation("location-id").name);
    }

    @Test
    void shouldSaveLocationAfterDeleteWhenRepositoryReturnsSnapshots() {
        SnapshotLocationRepository repository = new SnapshotLocationRepository();
        LocationService service = new LocationService(repository);
        OffsetDateTime now = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        repository.save(new StoredLocation(
                "location-id",
                "user-id",
                "待删除",
                30.246026,
                120.150717,
                "浙江省杭州市西湖区",
                "scenic",
                "manual",
                now,
                now.plusHours(1),
                now,
                now,
                null
        ));
        AuthContext.setCurrentUser(new AuthenticatedUser("user-id", "access_test-token"));

        service.deleteLocation(
                "Bearer access_test-token",
                "location-id",
                new DeleteLocationRequest(true)
        );

        assertTrue(repository.storedLocation("location-id").deletedAt != null);
    }

    private static final class AtomicCreateLocationRepository implements LocationRepository {
        private final Map<String, StoredLocation> locationsById = new HashMap<>();
        private final Map<String, String> locationIdsByIdempotencyScope = new HashMap<>();
        private boolean atomicCreateCalled;

        @Override
        public Optional<StoredLocation> findById(String locationId) {
            return Optional.ofNullable(locationsById.get(locationId));
        }

        @Override
        public Optional<StoredLocation> findByIdempotencyScope(String idempotencyScope) {
            String locationId = locationIdsByIdempotencyScope.get(idempotencyScope);
            return locationId == null ? Optional.empty() : findById(locationId);
        }

        @Override
        public Collection<StoredLocation> findAll() {
            return locationsById.values();
        }

        @Override
        public void save(StoredLocation location) {
            throw new AssertionError("创建地点必须通过原子保存入口写入地点和幂等映射");
        }

        @Override
        public void saveCreatedLocation(StoredLocation location, String idempotencyScope) {
            atomicCreateCalled = true;
            locationsById.put(location.locationId, location);
            locationIdsByIdempotencyScope.put(idempotencyScope, location.locationId);
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String locationId) {
            throw new AssertionError("创建地点必须通过原子保存入口写入地点和幂等映射");
        }
    }

    private static final class SnapshotLocationRepository implements LocationRepository {
        private final Map<String, StoredLocation> locationsById = new HashMap<>();

        @Override
        public Optional<StoredLocation> findById(String locationId) {
            return Optional.ofNullable(locationsById.get(locationId)).map(SnapshotLocationRepository::copyOf);
        }

        @Override
        public Optional<StoredLocation> findByIdempotencyScope(String idempotencyScope) {
            return Optional.empty();
        }

        @Override
        public Collection<StoredLocation> findAll() {
            return locationsById.values().stream()
                    .map(SnapshotLocationRepository::copyOf)
                    .toList();
        }

        @Override
        public void save(StoredLocation location) {
            locationsById.put(location.locationId, copyOf(location));
        }

        @Override
        public void saveIdempotencyMapping(String idempotencyScope, String locationId) {
        }

        private StoredLocation storedLocation(String locationId) {
            return locationsById.get(locationId);
        }

        private static StoredLocation copyOf(StoredLocation location) {
            return new StoredLocation(
                    location.locationId,
                    location.userId,
                    location.name,
                    location.latitude,
                    location.longitude,
                    location.address,
                    location.placeType,
                    location.source,
                    location.startedAt,
                    location.endedAt,
                    location.createdAt,
                    location.updatedAt,
                    location.deletedAt
            );
        }
    }
}
