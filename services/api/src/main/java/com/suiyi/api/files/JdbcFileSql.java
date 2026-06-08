package com.suiyi.api.files;

import java.sql.Types;

final class JdbcFileSql {

    static final String FIND_FILE_BY_ID = """
            SELECT id, user_id, bucket, object_key, file_type, mime_type, size_bytes,
                   width, height, duration_ms, taken_at, thumbnail_file_id,
                   storage_status, checksum, metadata ->> 'uploadExpiresAt' AS upload_expires_at,
                   created_at, updated_at, deleted_at
            FROM files
            WHERE id = ?
            """;

    static final String FIND_PENDING_FILE_BY_ID = """
            SELECT id, user_id, bucket, object_key, file_type, mime_type, size_bytes,
                   width, height, duration_ms, taken_at, thumbnail_file_id,
                   storage_status, checksum, metadata ->> 'uploadExpiresAt' AS upload_expires_at,
                   created_at, updated_at, deleted_at
            FROM files
            WHERE id = ?
              AND user_id = ?
              AND storage_status = 'uploading'
              AND deleted_at IS NULL
            """;

    static final String FIND_AVAILABLE_FILE_BY_ID = """
            SELECT id, user_id, bucket, object_key, file_type, mime_type, size_bytes,
                   width, height, duration_ms, taken_at, thumbnail_file_id,
                   storage_status, checksum, metadata ->> 'uploadExpiresAt' AS upload_expires_at,
                   created_at, updated_at, deleted_at
            FROM files
            WHERE id = ?
              AND user_id = ?
              AND storage_status = 'available'
              AND deleted_at IS NULL
            """;

    static final String FIND_FILE_BY_IDEMPOTENCY_SCOPE = """
            SELECT f.id, f.user_id, f.bucket, f.object_key, f.file_type, f.mime_type, f.size_bytes,
                   f.width, f.height, f.duration_ms, f.taken_at, f.thumbnail_file_id,
                   f.storage_status, f.checksum, f.metadata ->> 'uploadExpiresAt' AS upload_expires_at,
                   f.created_at, f.updated_at, f.deleted_at
            FROM idempotency_keys ik
            JOIN files f ON f.id = ik.resource_id
            WHERE ik.idempotency_scope = ?
              AND ik.resource_type = 'file'
            """;

    static final String FIND_ALL_FILES = """
            SELECT id, user_id, bucket, object_key, file_type, mime_type, size_bytes,
                   width, height, duration_ms, taken_at, thumbnail_file_id,
                   storage_status, checksum, metadata ->> 'uploadExpiresAt' AS upload_expires_at,
                   created_at, updated_at, deleted_at
            FROM files
            ORDER BY created_at DESC, id DESC
            """;

    static final String UPSERT_FILE = """
            INSERT INTO files (
                id, user_id, bucket, object_key, file_type, mime_type, size_bytes,
                width, height, duration_ms, taken_at, thumbnail_file_id,
                storage_status, checksum, metadata, created_at, updated_at, deleted_at
            )
            VALUES (?, ?, ?, ?, ?::file_type, ?, ?, ?, ?, ?, ?, ?, ?::storage_status, ?, jsonb_build_object('uploadExpiresAt', ?), ?, ?, ?)
            ON CONFLICT (id) DO UPDATE SET
                bucket = EXCLUDED.bucket,
                object_key = EXCLUDED.object_key,
                file_type = EXCLUDED.file_type,
                mime_type = EXCLUDED.mime_type,
                size_bytes = EXCLUDED.size_bytes,
                width = EXCLUDED.width,
                height = EXCLUDED.height,
                duration_ms = EXCLUDED.duration_ms,
                taken_at = EXCLUDED.taken_at,
                thumbnail_file_id = EXCLUDED.thumbnail_file_id,
                storage_status = EXCLUDED.storage_status,
                checksum = EXCLUDED.checksum,
                metadata = EXCLUDED.metadata,
                updated_at = EXCLUDED.updated_at,
                deleted_at = EXCLUDED.deleted_at
            WHERE files.user_id = EXCLUDED.user_id
            """;

    static final int[] UPSERT_FILE_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.BIGINT,
            Types.INTEGER,
            Types.INTEGER,
            Types.INTEGER,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE
    };

    static final String SAVE_IDEMPOTENCY_MAPPING = """
            INSERT INTO idempotency_keys (idempotency_scope, resource_type, resource_id, user_id)
            SELECT ?, ?, id, user_id
            FROM files
            WHERE id = ?
            ON CONFLICT (idempotency_scope) DO NOTHING
            """;

    private JdbcFileSql() {
    }
}
