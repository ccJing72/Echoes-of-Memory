package com.suiyi.worker.task;

import java.util.EnumSet;
import java.util.Set;

public enum GenerationTaskStatus {
    PENDING("pending"),
    QUEUED("queued"),
    PROCESSING("processing"),
    RETRYING("retrying"),
    SUCCEEDED("succeeded"),
    FAILED("failed"),
    CANCELLED("cancelled"),
    TIMEOUT("timeout");

    private final String wireValue;

    GenerationTaskStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public boolean canTransitionTo(GenerationTaskStatus target) {
        return allowedTargets().contains(target);
    }

    private Set<GenerationTaskStatus> allowedTargets() {
        // 状态机与数据库 DDL 和后端接口清单保持一致。
        return switch (this) {
            case PENDING -> EnumSet.of(QUEUED);
            case QUEUED -> EnumSet.of(PROCESSING, CANCELLED);
            case PROCESSING -> EnumSet.of(SUCCEEDED, FAILED, RETRYING, TIMEOUT);
            case RETRYING -> EnumSet.of(QUEUED);
            case FAILED -> EnumSet.of(RETRYING);
            case TIMEOUT -> EnumSet.of(FAILED);
            case SUCCEEDED, CANCELLED -> EnumSet.noneOf(GenerationTaskStatus.class);
        };
    }
}
