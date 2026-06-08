package com.suiyi.api.locations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

class JdbcLocationRepositoryTest {

    private static final String LOCATION_ID = "55555555-5555-5555-5555-555555555555";
    private static final String USER_ID = "22222222-2222-2222-2222-222222222222";

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SimpleTransactionStatus transactionStatus = new SimpleTransactionStatus();
    private final JdbcLocationRepository repository = new JdbcLocationRepository(jdbcTemplate, transactionManager);

    @Test
    void saveCreatedLocationShouldPersistLocationAndIdempotencyMappingInOneTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredLocation location = storedLocation(null);

        repository.saveCreatedLocation(location, USER_ID + ":location-create-1");

        InOrder inOrder = inOrder(transactionManager, jdbcTemplate);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcLocationSql.UPSERT_LOCATION),
                aryEq(upsertArgs(location)),
                aryEq(JdbcLocationSql.UPSERT_LOCATION_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcLocationSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":location-create-1", "location", uuid(LOCATION_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
        inOrder.verify(transactionManager).commit(transactionStatus);
    }

    @Test
    void findActiveByIdForUserShouldUseUserScopedSql() {
        StoredLocation row = storedLocation(null);
        when(jdbcTemplate.query(
                eq(JdbcLocationSql.FIND_ACTIVE_LOCATION_BY_ID),
                aryEq(new Object[]{uuid(LOCATION_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(row));

        Optional<StoredLocation> location = repository.findActiveByIdForUser(LOCATION_ID, USER_ID);

        assertEquals("西湖边", location.orElseThrow().name);
    }

    @Test
    void findActiveLocationsForUserShouldUseUserScopedKeysetSql() {
        OffsetDateTime startAt = OffsetDateTime.parse("2026-06-01T00:00:00+08:00");
        OffsetDateTime endAt = OffsetDateTime.parse("2026-06-30T23:59:59+08:00");
        OffsetDateTime cursorCreatedAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        StoredLocation row = storedLocation(null);
        Object[] expectedArgs = new Object[]{
                uuid(USER_ID),
                "scenic",
                "scenic",
                startAt,
                startAt,
                endAt,
                endAt,
                cursorCreatedAt,
                cursorCreatedAt,
                cursorCreatedAt,
                uuid(LOCATION_ID),
                51
        };

        when(jdbcTemplate.query(
                eq(JdbcLocationSql.LIST_ACTIVE_LOCATIONS),
                aryEq(expectedArgs),
                aryEq(JdbcLocationSql.LIST_ACTIVE_LOCATIONS_TYPES),
                anyRowMapper()
        )).thenReturn(List.of(row));

        List<StoredLocation> locations = repository.findActiveLocationsForUser(
                USER_ID,
                "scenic",
                startAt,
                endAt,
                cursorCreatedAt,
                LOCATION_ID,
                51
        );

        assertEquals(LOCATION_ID, locations.get(0).locationId);
    }

    @Test
    void saveIdempotencyMappingShouldPersistLocationScope() {
        repository.saveIdempotencyMapping(USER_ID + ":location-create-1", LOCATION_ID);

        verify(jdbcTemplate).update(
                eq(JdbcLocationSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":location-create-1", "location", uuid(LOCATION_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
    }

    private static StoredLocation storedLocation(OffsetDateTime deletedAt) {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-06-04T18:30:00+08:00");
        return new StoredLocation(
                LOCATION_ID,
                USER_ID,
                "西湖边",
                30.246026,
                120.150717,
                "浙江省杭州市西湖区",
                "scenic",
                "manual",
                OffsetDateTime.parse("2026-06-04T18:00:00+08:00"),
                OffsetDateTime.parse("2026-06-04T19:00:00+08:00"),
                createdAt,
                createdAt,
                deletedAt
        );
    }

    private static Object[] upsertArgs(StoredLocation location) {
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

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }

    @SuppressWarnings("unchecked")
    private static <T> RowMapper<T> anyRowMapper() {
        return any(RowMapper.class);
    }
}
