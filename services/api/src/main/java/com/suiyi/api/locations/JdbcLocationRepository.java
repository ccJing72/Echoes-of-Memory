package com.suiyi.api.locations;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("db")
class JdbcLocationRepository implements LocationRepository {

    private static final String LOCATION_RESOURCE_TYPE = "location";
    private static final int[] TWO_UUID_TYPES = new int[]{Types.OTHER, Types.OTHER};

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    JdbcLocationRepository(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<StoredLocation> findById(String locationId) {
        UUID locationUuid = parseUuid(locationId).orElse(null);
        if (locationUuid == null) {
            return Optional.empty();
        }

        List<StoredLocation> locations = jdbcTemplate.query(
                JdbcLocationSql.FIND_LOCATION_BY_ID,
                new Object[]{locationUuid},
                new int[]{Types.OTHER},
                this::mapLocation
        );
        return locations.stream().findFirst();
    }

    @Override
    public Optional<StoredLocation> findActiveByIdForUser(String locationId, String userId) {
        Optional<UUID> locationUuid = parseUuid(locationId);
        Optional<UUID> userUuid = parseUuid(userId);
        if (locationUuid.isEmpty() || userUuid.isEmpty()) {
            return Optional.empty();
        }

        List<StoredLocation> locations = jdbcTemplate.query(
                JdbcLocationSql.FIND_ACTIVE_LOCATION_BY_ID,
                new Object[]{locationUuid.get(), userUuid.get()},
                TWO_UUID_TYPES,
                this::mapLocation
        );
        return locations.stream().findFirst();
    }

    @Override
    public Optional<StoredLocation> findByIdempotencyScope(String idempotencyScope) {
        List<StoredLocation> locations = jdbcTemplate.query(
                JdbcLocationSql.FIND_LOCATION_BY_IDEMPOTENCY_SCOPE,
                new Object[]{idempotencyScope},
                new int[]{Types.VARCHAR},
                this::mapLocation
        );
        return locations.stream().findFirst();
    }

    @Override
    public Collection<StoredLocation> findAll() {
        return jdbcTemplate.query(
                JdbcLocationSql.FIND_ALL_LOCATIONS,
                this::mapLocation
        );
    }

    @Override
    public List<StoredLocation> findActiveLocationsForUser(
            String userId,
            String placeType,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            OffsetDateTime cursorCreatedAt,
            String cursorLocationId,
            int limit
    ) {
        UUID cursorLocationUuid = cursorLocationId == null ? null : uuid(cursorLocationId);
        return jdbcTemplate.query(
                JdbcLocationSql.LIST_ACTIVE_LOCATIONS,
                new Object[]{
                        uuid(userId),
                        placeType,
                        placeType,
                        startAt,
                        startAt,
                        endAt,
                        endAt,
                        cursorCreatedAt,
                        cursorCreatedAt,
                        cursorCreatedAt,
                        cursorLocationUuid,
                        limit
                },
                JdbcLocationSql.LIST_ACTIVE_LOCATIONS_TYPES,
                this::mapLocation
        );
    }

    @Override
    public void save(StoredLocation location) {
        transactionTemplate.executeWithoutResult(status -> saveLocation(location));
    }

    @Override
    public void saveCreatedLocation(StoredLocation location, String idempotencyScope) {
        transactionTemplate.executeWithoutResult(status -> {
            saveLocation(location);
            saveIdempotencyMappingInCurrentTransaction(idempotencyScope, location.locationId);
        });
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String locationId) {
        saveIdempotencyMappingInCurrentTransaction(idempotencyScope, locationId);
    }

    private void saveLocation(StoredLocation location) {
        jdbcTemplate.update(
                JdbcLocationSql.UPSERT_LOCATION,
                upsertArgs(location),
                JdbcLocationSql.UPSERT_LOCATION_TYPES
        );
    }

    private Object[] upsertArgs(StoredLocation location) {
        return new Object[]{
                uuid(location.locationId),
                uuid(location.userId),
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
        };
    }

    private void saveIdempotencyMappingInCurrentTransaction(String idempotencyScope, String locationId) {
        parseUuid(locationId).ifPresent(locationUuid -> jdbcTemplate.update(
                JdbcLocationSql.SAVE_IDEMPOTENCY_MAPPING,
                new Object[]{idempotencyScope, LOCATION_RESOURCE_TYPE, locationUuid},
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER}
        ));
    }

    private StoredLocation mapLocation(ResultSet rs, int rowNum) throws SQLException {
        return new StoredLocation(
                uuidString(rs, "id"),
                uuidString(rs, "user_id"),
                rs.getString("name"),
                nullableNumeric(rs, "latitude"),
                nullableNumeric(rs, "longitude"),
                rs.getString("address"),
                rs.getString("place_type"),
                rs.getString("source"),
                rs.getObject("started_at", OffsetDateTime.class),
                rs.getObject("ended_at", OffsetDateTime.class),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class),
                rs.getObject("deleted_at", OffsetDateTime.class)
        );
    }

    private String uuidString(ResultSet rs, String columnName) throws SQLException {
        return rs.getObject(columnName, UUID.class).toString();
    }

    private Double nullableNumeric(ResultSet rs, String columnName) throws SQLException {
        BigDecimal value = rs.getBigDecimal(columnName);
        return value == null ? null : value.doubleValue();
    }

    private UUID uuid(String value) {
        return UUID.fromString(value);
    }

    private Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
