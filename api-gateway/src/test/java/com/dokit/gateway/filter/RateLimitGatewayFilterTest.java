package com.dokit.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RateLimitGatewayFilterTest {

    private RateLimitGatewayFilter filter;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        ObjectProvider<ReactiveStringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        filter = new RateLimitGatewayFilter(provider);
        ReflectionTestUtils.setField(filter, "enabled", true);
        ReflectionTestUtils.setField(filter, "requestsPerMinute", 2);
        ReflectionTestUtils.setField(filter, "redisEnabled", false);
    }

    @Test
    void requestsWithinLimit_shouldPassAndReturn429WhenExceeded() {
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        // Request 1
        MockServerWebExchange ex1 = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/documents").header("X-User-Id", "u1").build());
        filter.filter(ex1, chain).block();
        assertEquals("1", ex1.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));

        // Request 2
        MockServerWebExchange ex2 = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/documents").header("X-User-Id", "u1").build());
        filter.filter(ex2, chain).block();
        assertEquals("0", ex2.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));

        // Request 3 -> 429
        MockServerWebExchange ex3 = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/documents").header("X-User-Id", "u1").build());
        filter.filter(ex3, chain).block();
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex3.getResponse().getStatusCode());
    }
}
