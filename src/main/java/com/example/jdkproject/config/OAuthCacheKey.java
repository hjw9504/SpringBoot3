package com.example.jdkproject.config;

public final class OAuthCacheKey {

    private OAuthCacheKey() {}

    /** oauth:{state} */
    public static final String STATE_PREFIX = "oauth:%s";

    /** state 유효 시간: 10분 (ms) */
    public static final long STATE_TTL = 10 * 60 * 1000L;

    public static String stateKey(String state) {
        return String.format(STATE_PREFIX, state);
    }
}
