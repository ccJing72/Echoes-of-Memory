package com.suiyi.api.records;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcRecordSqlTest {

    @Test
    void listActiveRecordsSqlMustKeepUserScopeSoftDeleteStatusAndKeysetCursor() {
        String sql = normalizeSql(JdbcRecordSql.LIST_ACTIVE_RECORDS);

        assertTrue(sql.contains("from records"));
        assertTrue(sql.contains("user_id = ?"));
        assertTrue(sql.contains("status = 'active'"));
        assertTrue(sql.contains("deleted_at is null"));
        assertTrue(sql.contains("(? is null or type = ?::record_type)"));
        assertTrue(sql.contains("occurred_at >= coalesce(?, occurred_at)"));
        assertTrue(sql.contains("occurred_at <= coalesce(?, occurred_at)"));
        assertTrue(sql.contains("(? is null or occurred_at < ? or (occurred_at = ? and id < ?))"));
        assertTrue(sql.contains("order by occurred_at desc, id desc"));
        assertTrue(sql.contains("limit ?"));
    }

    @Test
    void recordDetailSqlMustUseCurrentUserAndOnlyActiveVisibleRecords() {
        String sql = normalizeSql(JdbcRecordSql.FIND_ACTIVE_RECORD_BY_ID);

        assertTrue(sql.contains("from records"));
        assertTrue(sql.contains("id = ?"));
        assertTrue(sql.contains("user_id = ?"));
        assertTrue(sql.contains("status = 'active'"));
        assertTrue(sql.contains("deleted_at is null"));
    }

    @Test
    void bindingSqlMustRebuildRecordFilesWithinUserScope() {
        String deleteSql = normalizeSql(JdbcRecordSql.DELETE_RECORD_FILES_FOR_RECORD);
        String insertSql = normalizeSql(JdbcRecordSql.INSERT_RECORD_FILE);

        assertTrue(deleteSql.contains("delete from record_files"));
        assertTrue(deleteSql.contains("record_id = ?"));
        assertTrue(deleteSql.contains("user_id = ?"));

        assertTrue(insertSql.contains("insert into record_files"));
        assertTrue(insertSql.contains("record_id"));
        assertTrue(insertSql.contains("file_id"));
        assertTrue(insertSql.contains("user_id"));
        assertTrue(insertSql.contains("role"));
        assertTrue(insertSql.contains("sort_order"));
    }

    private static String normalizeSql(String sql) {
        return sql.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
