package com.dokit.common.constants;

/**
 * HTTP header names used by the API Gateway to propagate authenticated user context
 * to downstream microservices.
 */
public final class SecurityHeaders {

    private SecurityHeaders() {
    }

    public static final String USER_ID = "X-User-Id";
    public static final String USER_EMAIL = "X-User-Email";
    public static final String USER_ROLE = "X-User-Role";
}
