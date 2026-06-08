package com.suiyi.api.common.logging;

import java.util.regex.Pattern;

public final class SensitiveDataMasker {

    private static final Pattern MAINLAND_PHONE = Pattern.compile("(?<!\\d)(1\\d{2})\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern TOKEN_VALUE = Pattern.compile("(?i)(token=)[^\\s&]+");
    private static final Pattern PASSWORD_VALUE = Pattern.compile("(?i)(password=)[^\\s&]+");

    private SensitiveDataMasker() {
    }

    public static String mask(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }

        String masked = MAINLAND_PHONE.matcher(input).replaceAll("$1****$2");
        masked = TOKEN_VALUE.matcher(masked).replaceAll("$1***");
        return PASSWORD_VALUE.matcher(masked).replaceAll("$1***");
    }
}
