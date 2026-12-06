package com.dokit.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-client fixed-window rate limiter supporting Redis (Docker mode) and in-memory fallback (local mode).
 */
@Slf4j
@Component
public class RateLimitGatewayFilter implements GlobalFilter, Ordered {

    private final ReactiveStringRedisTemplate redisTemplate;

    @Value("${dokit.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${dokit.rate-limit.requests-per-minute:120}")
    private int requestsPerMinute;

    @Value("${dokit.redis.enabled:false}")
    private boolean redisEnabled;

    private final Map<String, WindowCounter> localCounters = new ConcurrentHashMap<>();

    public RateLimitGatewayFilter(ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled || HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        String clientKey = resolveClientKey(exchange.getRequest());

        if (redisEnabled && redisTemplate != null) {
            return enforceRedisRateLimit(clientKey, exchange, chain);
        }
        return enforceInMemoryRateLimit(clientKey, exchange, chain);
    }

    private Mono<Void> enforceRedisRateLimit(String clientKey, ServerWebExchange exchange, GatewayFilterChain chain) {
        long currentMinute = System.currentTimeMillis() / 60000L;
        String key = "dokit:ratelimit:" + clientKey + ":" + currentMinute;

        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    Mono<Boolean> expireMono = count == 1
                            ? redisTemplate.expire(key, Duration.ofMinutes(2))
                            : Mono.just(true);
                    return expireMono.then(handleCount(count, exchange, chain));
                })
                .onErrorResume(ex -> {
                    log.warn("Redis rate limit fallback to local due to: {}", ex.getMessage());
                    return enforceInMemoryRateLimit(clientKey, exchange, chain);
                });
    }

    private Mono<Void> enforceInMemoryRateLimit(String clientKey, ServerWebExchange exchange, GatewayFilterChain chain) {
        long currentMinute = System.currentTimeMillis() / 60000L;
        WindowCounter counter = localCounters.compute(clientKey, (k, existing) -> {
            if (existing == null || existing.minute != currentMinute) {
                return new WindowCounter(currentMinute);
            }
            return existing;
        });

        // Cleanup stale entries occasionally
        if (localCounters.size() > 1000) {
            localCounters.entrySet().removeIf(e -> e.getValue().minute < currentMinute);
        }

        long count = counter.count.incrementAndGet();
        return handleCount(count, exchange, chain);
    }

    private Mono<Void> handleCount(long count, ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse response = exchange.getResponse();
        long remaining = Math.max(0, requestsPerMinute - count);
        response.getHeaders().set("X-RateLimit-Limit", String.valueOf(requestsPerMinute));
        response.getHeaders().set("X-RateLimit-Remaining", String.valueOf(remaining));

        if (count > requestsPerMinute) {
            log.warn("Rate limit exceeded ({}/{})", count, requestsPerMinute);
            response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            String body = "{\"success\":false,\"error\":\"Rate limit exceeded. Please try again shortly.\"}";
            DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
            return response.writeWith(Mono.just(buffer));
        }

        return chain.filter(exchange);
    }

    private String resolveClientKey(ServerHttpRequest request) {
        String userId = request.getHeaders().getFirst("X-User-Id");
        if (userId != null && !userId.isBlank()) {
            return "user:" + userId;
        }
        if (request.getRemoteAddress() != null && request.getRemoteAddress().getAddress() != null) {
            return "ip:" + request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "ip:unknown";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private static class WindowCounter {
        final long minute;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long minute) {
            this.minute = minute;
        }
    }
}
