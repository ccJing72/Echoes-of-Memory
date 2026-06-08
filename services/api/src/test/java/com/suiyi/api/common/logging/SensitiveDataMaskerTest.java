package com.suiyi.api.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SensitiveDataMaskerTest {

    @Test
    void shouldMaskCommonSensitiveValues() {
        String raw = "phone=13812345678 token=secret-token password=plain";

        String masked = SensitiveDataMasker.mask(raw);

        assertThat(masked)
                .doesNotContain("13812345678")
                .doesNotContain("secret-token")
                .doesNotContain("plain")
                .contains("138****5678")
                .contains("token=***")
                .contains("password=***");
    }
}
