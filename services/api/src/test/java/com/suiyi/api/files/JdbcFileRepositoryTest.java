package com.suiyi.api.files;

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

class JdbcFileRepositoryTest {

    private static final String FILE_ID = "11111111-1111-1111-1111-111111111111";
    private static final String USER_ID = "22222222-2222-2222-2222-222222222222";

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SimpleTransactionStatus transactionStatus = new SimpleTransactionStatus();
    private final JdbcFileRepository repository = new JdbcFileRepository(jdbcTemplate, transactionManager);

    @Test
    void saveCreatedFileShouldPersistFileAndIdempotencyMappingInOneTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        StoredFile file = storedFile("uploading", null, null);

        repository.saveCreatedFile(file, USER_ID + ":file-upload-1");

        InOrder inOrder = inOrder(transactionManager, jdbcTemplate);
        inOrder.verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcFileSql.UPSERT_FILE),
                aryEq(upsertArgs(file)),
                aryEq(JdbcFileSql.UPSERT_FILE_TYPES)
        );
        inOrder.verify(jdbcTemplate).update(
                eq(JdbcFileSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":file-upload-1", "file", uuid(FILE_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
        inOrder.verify(transactionManager).commit(transactionStatus);
    }

    @Test
    void findPendingByIdForUserShouldUseUserScopedUploadingSql() {
        StoredFile row = storedFile("uploading", null, null);
        when(jdbcTemplate.query(
                eq(JdbcFileSql.FIND_PENDING_FILE_BY_ID),
                aryEq(new Object[]{uuid(FILE_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(row));

        Optional<StoredFile> file = repository.findPendingByIdForUser(FILE_ID, USER_ID);

        assertEquals("uploading", file.orElseThrow().storageStatus);
    }

    @Test
    void findAvailableByIdForUserShouldUseUserScopedAvailableSql() {
        StoredFile row = storedFile("available", OffsetDateTime.parse("2026-06-04T18:20:00+08:00"), null);
        when(jdbcTemplate.query(
                eq(JdbcFileSql.FIND_AVAILABLE_FILE_BY_ID),
                aryEq(new Object[]{uuid(FILE_ID), uuid(USER_ID)}),
                aryEq(new int[]{Types.OTHER, Types.OTHER}),
                anyRowMapper()
        )).thenReturn(List.of(row));

        Optional<StoredFile> file = repository.findAvailableByIdForUser(FILE_ID, USER_ID);

        assertEquals("available", file.orElseThrow().storageStatus);
    }

    @Test
    void saveIdempotencyMappingShouldPersistFileScope() {
        repository.saveIdempotencyMapping(USER_ID + ":file-upload-1", FILE_ID);

        verify(jdbcTemplate).update(
                eq(JdbcFileSql.SAVE_IDEMPOTENCY_MAPPING),
                aryEq(new Object[]{USER_ID + ":file-upload-1", "file", uuid(FILE_ID)}),
                aryEq(new int[]{Types.VARCHAR, Types.VARCHAR, Types.OTHER})
        );
    }

    private static StoredFile storedFile(String storageStatus, OffsetDateTime takenAt, OffsetDateTime deletedAt) {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-06-04T18:00:00+08:00");
        return new StoredFile(
                FILE_ID,
                USER_ID,
                "suiyi-private-dev",
                "users/%s/photo/%s".formatted(USER_ID, FILE_ID),
                "image",
                "image/jpeg",
                204800,
                1280,
                960,
                null,
                takenAt,
                null,
                storageStatus,
                "sha256-demo",
                OffsetDateTime.parse("2026-06-04T18:15:00+08:00"),
                createdAt,
                createdAt,
                deletedAt
        );
    }

    private static Object[] upsertArgs(StoredFile file) {
        return new Object[]{
                uuid(file.fileId),
                uuid(file.userId),
                file.bucket,
                file.objectKey,
                file.fileType,
                file.mimeType,
                file.sizeBytes,
                file.width,
                file.height,
                file.durationMs == null ? null : file.durationMs.intValue(),
                file.takenAt,
                null,
                file.storageStatus,
                file.checksum,
                file.uploadExpiresAt.toString(),
                file.createdAt,
                file.updatedAt,
                file.deletedAt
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
