package com.suiyi.api.locations;

import java.sql.Types;

final class JdbcLocationSql {

    static final String FIND_LOCATION_BY_ID = """
            SELECT id, user_id, name, latitude, longitude, address, place_type, source,
                   started_at, ended_at, created_at, updated_at, deleted_at
            FROM locations
            WHERE id = ?
            """;

    static final String FIND_ACTIVE_LOCATION_BY_ID = """
            SELECT id, user_id, name, latitude, longitude, address, place_type, source,
                   started_at, ended_at, created_at, updated_at, deleted_at
            FROM locations
            WHERE id = ?
              AND user_id = ?
              AND deleted_at IS NULL
            """;

    static final String FIND_ALL_LOCATIONS = """
            SELECT id, user_id, name, latitude, longitude, address, place_type, source,
                   started_at, ended_at, created_at, updated_at, deleted_at
            FROM locations
            ORDER BY created_at DESC, id DESC
            """;

    static final String FIND_LOCATION_BY_IDEMPOTENCY_SCOPE = """
            SELECT l.id, l.user_id, l.name, l.latitude, l.longitude, l.address, l.place_type, l.source,
                   l.started_at, l.ended_at, l.created_at, l.updated_at, l.deleted_at
            FROM idempotency_keys ik
            JOIN locations l ON l.id = ik.resource_id
            WHERE ik.idempotency_scope = ?
              AND ik.resource_type = 'location'
            """;

    static final String LIST_ACTIVE_LOCATIONS = """
            SELECT id, user_id, name, latitude, longitude, address, place_type, source,
                   started_at, ended_at, created_at, updated_at, deleted_at
            FROM locations
            WHERE user_id = ?
              AND deleted_at IS NULL
              AND (? IS NULL OR place_type = ?)
              AND (? IS NULL OR started_at IS NULL OR started_at >= ?)
              AND (? IS NULL OR ended_at IS NULL OR ended_at <= ?)
              AND (? IS NULL OR created_at < ? OR (created_at = ? AND id < ?))
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;

    static final int[] LIST_ACTIVE_LOCATIONS_TYPES = new int[]{
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.OTHER,
            Types.INTEGER
    };

    static final String UPSERT_LOCATION = """
            INSERT INTO locations (
                id, user_id, name, latitude, longitude, address, place_type, source,
                started_at, ended_at, created_at, updated_at, deleted_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?::location_source, ?, ?, ?, ?, ?)
            ON CONFLICT (id) DO UPDATE SET
                name = EXCLUDED.name,
                latitude = EXCLUDED.latitude,
                longitude = EXCLUDED.longitude,
                address = EXCLUDED.address,
                place_type = EXCLUDED.place_type,
                source = EXCLUDED.source,
                started_at = EXCLUDED.started_at,
                ended_at = EXCLUDED.ended_at,
                updated_at = EXCLUDED.updated_at,
                deleted_at = EXCLUDED.deleted_at
            WHERE locations.user_id = EXCLUDED.user_id
            """;

    static final int[] UPSERT_LOCATION_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.DOUBLE,
            Types.DOUBLE,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE
    };

    static final String SAVE_IDEMPOTENCY_MAPPING = """
            INSERT INTO idempotency_keys (idempotency_scope, resource_type, resource_id, user_id)
            SELECT ?, ?, id, user_id
            FROM locations
            WHERE id = ?
            ON CONFLICT (idempotency_scope) DO NOTHING
            """;

    private JdbcLocationSql() {
    }
}
