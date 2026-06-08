package com.suiyi.worker.stream;

public final class RedisStreamContract {

    public static final String GENERATION_STREAM = "suiyi:generation:stream";
    public static final String ASR_STREAM = "suiyi:asr:stream";
    public static final String IMAGE_SUMMARY_STREAM = "suiyi:image-summary:stream";
    public static final String COMPENSATION_STREAM = "suiyi:compensation:stream";

    public static final String GENERATION_CONSUMER_GROUP = "generation-workers";
    public static final String ASR_CONSUMER_GROUP = "asr-workers";
    public static final String IMAGE_SUMMARY_CONSUMER_GROUP = "image-summary-workers";
    public static final String COMPENSATION_CONSUMER_GROUP = "compensation-workers";

    private RedisStreamContract() {
    }
}
