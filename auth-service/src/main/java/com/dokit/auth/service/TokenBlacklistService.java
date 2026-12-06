package com.dokit.auth.service;

/**
 * Abstracts JWT token blacklisting on logout (Redis in production/Docker, in-memory locally).
 */
public interface TokenBlacklistService {

    void blacklistToken(String token, long ttlMillis);

    boolean isBlacklisted(String token);
}
