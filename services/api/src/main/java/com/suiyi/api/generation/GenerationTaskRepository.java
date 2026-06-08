package com.suiyi.api.generation;

import java.util.Collection;
import java.util.Optional;

interface GenerationTaskRepository {
    Optional<StoredGenerationTask> findById(String taskId);

    default Optional<StoredGenerationTask> findByIdForUser(String taskId, String userId) {
        return findById(taskId)
                .filter(task -> userId.equals(task.userId));
    }

    Optional<StoredGenerationTask> findByIdempotencyScope(String idempotencyScope);

    Collection<StoredGenerationTask> findAll();

    void save(StoredGenerationTask task);

    default StoredGenerationTask saveCreatedTask(StoredGenerationTask task, String idempotencyScope) {
        save(task);
        saveIdempotencyMapping(idempotencyScope, task.taskId);
        return findByIdempotencyScope(idempotencyScope).orElse(task);
    }

    void saveIdempotencyMapping(String idempotencyScope, String taskId);
}
