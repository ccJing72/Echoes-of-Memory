package com.suiyi.api.files;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!db")
class InMemoryFileRepository implements FileRepository {

    private final ConcurrentMap<String, StoredFile> filesById = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> fileIdsByIdempotencyScope = new ConcurrentHashMap<>();

    @Override
    public Optional<StoredFile> findById(String fileId) {
        return Optional.ofNullable(filesById.get(fileId));
    }

    @Override
    public Optional<StoredFile> findByIdempotencyScope(String idempotencyScope) {
        String fileId = fileIdsByIdempotencyScope.get(idempotencyScope);
        if (fileId == null) {
            return Optional.empty();
        }
        return findById(fileId);
    }

    @Override
    public Collection<StoredFile> findAll() {
        return filesById.values();
    }

    @Override
    public void save(StoredFile file) {
        filesById.put(file.fileId, file);
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String fileId) {
        fileIdsByIdempotencyScope.put(idempotencyScope, fileId);
    }
}
