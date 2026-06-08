package com.suiyi.api.locations;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!db")
class InMemoryLocationRepository implements LocationRepository {

    private final ConcurrentMap<String, StoredLocation> locationsById = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> locationIdsByIdempotencyScope = new ConcurrentHashMap<>();

    @Override
    public Optional<StoredLocation> findById(String locationId) {
        return Optional.ofNullable(locationsById.get(locationId));
    }

    @Override
    public Optional<StoredLocation> findByIdempotencyScope(String idempotencyScope) {
        String locationId = locationIdsByIdempotencyScope.get(idempotencyScope);
        if (locationId == null) {
            return Optional.empty();
        }
        return findById(locationId);
    }

    @Override
    public Collection<StoredLocation> findAll() {
        return locationsById.values();
    }

    @Override
    public void save(StoredLocation location) {
        locationsById.put(location.locationId, location);
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String locationId) {
        locationIdsByIdempotencyScope.put(idempotencyScope, locationId);
    }
}
