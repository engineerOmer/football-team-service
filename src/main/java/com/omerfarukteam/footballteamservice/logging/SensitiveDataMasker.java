package com.omerfarukteam.footballteamservice.logging;

import java.util.regex.Pattern;

public final class SensitiveDataMasker {

    private static final Pattern NATIONAL_ID = Pattern.compile("(?<!\\d)\\d{11}(?!\\d)");

    private static final String MASK = "***********";

    private SensitiveDataMasker() {
    }

    public static String mask(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return NATIONAL_ID.matcher(value).replaceAll(MASK);
    }
}
