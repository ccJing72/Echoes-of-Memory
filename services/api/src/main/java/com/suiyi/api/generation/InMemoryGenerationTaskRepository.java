package com.suiyi.api.generation;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!db")
class InMemoryGenerationTaskRepository implements GenerationTaskRepository {

    private final ConcurrentMap<String, StoredGenerationTask> tasksById = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> taskIdsByIdempotencyScope = new ConcurrentHashMap<>();

    @Override
    public Optional<StoredGenerationTask> findById(String taskId) {
        return Optional.ofNullable(tasksById.get(taskId));
    }

    @Override
    public Optional<StoredGenerationTask> findByIdempotencyScope(String idempotencyScope) {
        String taskId = taskIdsByIdempotencyScope.get(idempotencyScope);
        if (taskId == null) {
            return Optional.empty();
        }
        return findById(taskId);
    }

    @Override
    public Collection<StoredGenerationTask> findAll() {
        return tasksById.values();
    }

    @Override
    public void save(StoredGenerationTask task) {
        tasksById.put(task.taskId, task);
    }

    @Override
    public StoredGenerationTask saveCreatedTask(StoredGenerationTask task, String idempotencyScope) {
        String taskId = taskIdsByIdempotencyScope.computeIfAbsent(idempotencyScope, scope -> {
            tasksById.put(task.taskId, task);
            return task.taskId;
        });
        return findById(taskId).orElse(task);
    }

    @Override
    public void saveIdempotencyMapping(String idempotencyScope, String taskId) {
        taskIdsByIdempotencyScope.put(idempotencyScope, taskId);
    }
}
