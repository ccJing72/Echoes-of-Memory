package com.suiyi.api.generation;

import java.sql.Types;

final class JdbcGenerationTaskSql {

    static final String FIND_TASK_BY_ID = """
            SELECT id, user_id, task_type, style, status, start_date, end_date,
                   input_record_ids, input_file_ids, input_location_ids,
                   result_memory_id, error_code, error_message, quota_charged,
                   idempotency_key, progress, queued_at
            FROM generation_tasks
            WHERE id = ?
            """;

    static final String FIND_TASK_BY_ID_FOR_USER = """
            SELECT id, user_id, task_type, style, status, start_date, end_date,
                   input_record_ids, input_file_ids, input_location_ids,
                   result_memory_id, error_code, error_message, quota_charged,
                   idempotency_key, progress, queued_at
            FROM generation_tasks
            WHERE id = ?
              AND user_id = ?
            """;

    static final String FIND_TASK_BY_IDEMPOTENCY_SCOPE = """
            SELECT gt.id, gt.user_id, gt.task_type, gt.style, gt.status, gt.start_date, gt.end_date,
                   gt.input_record_ids, gt.input_file_ids, gt.input_location_ids,
                   gt.result_memory_id, gt.error_code, gt.error_message, gt.quota_charged,
                   gt.idempotency_key, gt.progress, gt.queued_at
            FROM idempotency_keys ik
            JOIN generation_tasks gt ON gt.id = ik.resource_id
            WHERE ik.idempotency_scope = ?
              AND ik.resource_type = 'generation_task'
            """;

    static final String FIND_TASK_BY_USER_IDEMPOTENCY_KEY = """
            SELECT id, user_id, task_type, style, status, start_date, end_date,
                   input_record_ids, input_file_ids, input_location_ids,
                   result_memory_id, error_code, error_message, quota_charged,
                   idempotency_key, progress, queued_at
            FROM generation_tasks
            WHERE user_id = ?
              AND idempotency_key = ?
            """;

    static final String FIND_ALL_TASKS = """
            SELECT id, user_id, task_type, style, status, start_date, end_date,
                   input_record_ids, input_file_ids, input_location_ids,
                   result_memory_id, error_code, error_message, quota_charged,
                   idempotency_key, progress, queued_at
            FROM generation_tasks
            ORDER BY queued_at DESC, id DESC
            """;

    static final String INSERT_CREATED_TASK = """
            INSERT INTO generation_tasks (
                id, user_id, task_type, style, status, start_date, end_date,
                input_record_ids, input_file_ids, input_location_ids,
                quota_charged, idempotency_key, progress, queued_at
            )
            VALUES (?, ?, ?::generation_task_type, ?::memory_style, ?::generation_task_status,
                    ?, ?, ?::uuid[], ?::uuid[], ?::uuid[], ?, ?, ?, ?)
            ON CONFLICT (user_id, idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
            """;

    static final int[] INSERT_CREATED_TASK_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.DATE,
            Types.DATE,
            Types.ARRAY,
            Types.ARRAY,
            Types.ARRAY,
            Types.BOOLEAN,
            Types.VARCHAR,
            Types.INTEGER,
            Types.TIMESTAMP_WITH_TIMEZONE
    };

    static final String UPSERT_TASK = """
            INSERT INTO generation_tasks (
                id, user_id, task_type, style, status, start_date, end_date,
                input_record_ids, input_file_ids, input_location_ids,
                quota_charged, idempotency_key, progress, queued_at,
                result_memory_id, error_code, error_message
            )
            VALUES (?, ?, ?::generation_task_type, ?::memory_style, ?::generation_task_status,
                    ?, ?, ?::uuid[], ?::uuid[], ?::uuid[], ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (id) DO UPDATE SET
                task_type = EXCLUDED.task_type,
                style = EXCLUDED.style,
                status = EXCLUDED.status,
                start_date = EXCLUDED.start_date,
                end_date = EXCLUDED.end_date,
                input_record_ids = EXCLUDED.input_record_ids,
                input_file_ids = EXCLUDED.input_file_ids,
                input_location_ids = EXCLUDED.input_location_ids,
                quota_charged = EXCLUDED.quota_charged,
                idempotency_key = EXCLUDED.idempotency_key,
                progress = EXCLUDED.progress,
                queued_at = EXCLUDED.queued_at,
                result_memory_id = EXCLUDED.result_memory_id,
                error_code = EXCLUDED.error_code,
                error_message = EXCLUDED.error_message,
                updated_at = now()
            WHERE generation_tasks.user_id = EXCLUDED.user_id
            """;

    static final int[] UPSERT_TASK_TYPES = new int[]{
            Types.OTHER,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.VARCHAR,
            Types.DATE,
            Types.DATE,
            Types.ARRAY,
            Types.ARRAY,
            Types.ARRAY,
            Types.BOOLEAN,
            Types.VARCHAR,
            Types.INTEGER,
            Types.TIMESTAMP_WITH_TIMEZONE,
            Types.OTHER,
            Types.VARCHAR,
            Types.VARCHAR
    };

    static final String SAVE_IDEMPOTENCY_MAPPING = """
            INSERT INTO idempotency_keys (idempotency_scope, resource_type, resource_id, user_id)
            SELECT ?, ?, id, user_id
            FROM generation_tasks
            WHERE id = ?
            ON CONFLICT (idempotency_scope) DO NOTHING
            """;

    private JdbcGenerationTaskSql() {
    }
}
