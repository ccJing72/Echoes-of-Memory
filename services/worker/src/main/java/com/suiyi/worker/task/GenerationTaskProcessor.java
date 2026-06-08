package com.suiyi.worker.task;

@FunctionalInterface
public interface GenerationTaskProcessor {

    GenerationTaskResult process(GenerationTaskMessage message);
}
