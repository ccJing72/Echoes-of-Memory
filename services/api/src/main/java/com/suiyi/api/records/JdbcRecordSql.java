package com.suiyi.api.records;

import java.sql.Types;

final class JdbcRecordSql {

    static final String FIND_RECORD_BY_ID = """
            SELECT id, user_id, type, status, text_content, audio_file_id, location_id,
                   occurred_at, created_at, updated_at, deleted_at
            FROM records
            WHERE id = ?
            """;

    static final String LIST_ACTIVE_RECORDS = """
            SELECT id, user_id, type, status, text_content, audio_file_id, location_id,
                   occurred_at, created_at, updated_at, deleted_at
            FROM records
            WHERE user_id = ?
              AND status = 'active'
              AND deleted_at IS NULL
              AND (? IS NULL OR type = ?::record_type)
              AND occurred_at >= COALESCE(?, occurred_at)
              AND occurred_at <= COALESCE(?, occurred_at)
              AND (? IS NULL OR occurred_at < ? OR (occurred_at = ? AND id < ?))
            ORDER BY occurred_at DESC, id DESC
            LIMIT ?
            """;

    static final int[] LIST_ACTIVE_RECORDS_TYPES = new int[]{
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.OTHER,
            Types.INTEGER
    };

    static final String FIND_ACTIVE_RECORD_BY_ID = """
            SELECT id, user_id, type, status, text_content, audio_file_id, location_id,
                   occurred_at, created_at, updated_at, deleted_at
            FROM records
            WHERE id = ?
              AND user_id = ?
              AND status = 'active'
              AND deleted_at IS NULL
            """;

    static final String FIND_ALL_RECORDS = """
            SELECT id, user_id, type, status, text_content, audio_file_id, location_id,
                   occurred_at, created_at, updated_at, deleted_at
            FROM records
            ORDER BY occurred_at DESC, id DESC
            """;

    static final String FIND_RECORD_BY_IDEMPOTENCY_SCOPE = """
            SELECT r.id, r.user_id, r.type, r.status, r.text_content, r.audio_file_id, r.location_id,
                   r.occurred_at, r.created_at, r.updated_at, r.deleted_at
            FROM idempotency_keys ik
            JOIN records r ON r.id = ik.resource_id
            WHERE ik.idempotency_scope = ?
              AND ik.resource_type = 'record'
            """;

    static final String UPSERT_RECORD = """
            INSERT INTO records (
                id, user_id, type, status, text_content, location_id,
                occurred_at, created_at, updated_at, deleted_at
            )
            VALUES (?, ?, ?::record_type, ?::record_status, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (id) DO UPDATE SET
                type = EXCLUDED.type,
                status = EXCLUDED.status,
                text_content = EXCLUDED.text_content,
                location_id = EXCLUDED.location_id,
                occurred_at = EXCLUDED.occurred_at,
                updated_at = EXCLUDED.updated_at,
                deleted_at = EXCLUDED.deleted_at
            WHERE records.user_id = EXCLUDED.user_id
            """;

    static final int[] UPSERT_RECORD_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.OTHER,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.TIMESTAMP_WITH_TIMEZONE
    };

    static final String DELETE_RECORD_FILES_FOR_RECORD = """
            DELETE FROM record_files
            WHERE record_id = ?
              AND user_id = ?
            """;

    static final String INSERT_RECORD_FILE = """
            INSERT INTO record_files (record_id, file_id, user_id, role, sort_order)
            VALUES (?, ?, ?, ?, ?)
            """;

    static final int[] INSERT_RECORD_FILE_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.INTEGER
    };

    static final String LIST_RECORD_FILE_IDS = """
            SELECT file_id
            FROM record_files
            WHERE record_id = ?
              AND user_id = ?
            ORDER BY sort_order ASC, created_at ASC, id ASC
            """;

    static final String SAVE_IDEMPOTENCY_MAPPING = """
            INSERT INTO idempotency_keys (idempotency_scope, resource_type, resource_id, user_id)
            SELECT ?, ?, id, user_id
            FROM records
            WHERE id = ?
            ON CONFLICT (idempotency_scope) DO NOTHING
            """;

    private JdbcRecordSql() {
    }
}
