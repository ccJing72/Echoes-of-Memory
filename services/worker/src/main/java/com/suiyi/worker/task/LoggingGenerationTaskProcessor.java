package com.suiyi.worker.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingGenerationTaskProcessor implements GenerationTaskProcessor {

    private static final Logger log = LoggerFactory.getLogger(LoggingGenerationTaskProcessor.class);
    private static final String SUPPORTED_EVENT_TYPE = "generation.memory.create";

    @Override
    public GenerationTaskResult process(GenerationTaskMessage message) {
        if (!SUPPORTED_EVENT_TYPE.equals(message.eventType())) {
            return GenerationTaskResult.failed(
                    message.taskId(),
                    "worker.unsupported_event_type",
                    "Worker 暂不支持该任务事件",
                    false
            );
        }

        // 当前阶段只保留最小处理契约，真实 AI 生成和数据库回写在 WK-04/WK-05 中接入。
        log.info("收到测试生成任务，taskId={}, traceId={}, attempt={}", message.taskId(), message.traceId(), message.attempt());
        return GenerationTaskResult.succeeded(message.taskId());
    }
}
