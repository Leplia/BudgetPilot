package org.budget.groupservice.grpc;

import io.grpc.BindableService;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.commonaudit.grpc.GrpcServerRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;

/** gRPC-сервер groupservice, канал к authservice и кэш карточек пользователей. */
@Configuration
public class GrpcConfig {

    @Bean
    public GrpcServerRunner grpcServer(@Value("${grpc.server.port}") int port,
                                       @Value("${grpc.server.in-process-name:}") String inProcessName,
                                       List<BindableService> services) {
        return new GrpcServerRunner(port, inProcessName, services);
    }

    @Bean
    public GrpcChannel authServiceChannel(@Value("${grpc.client.auth.address}") String address,
                                          @Value("${grpc.client.timeout-ms:2000}") long timeoutMs,
                                          @Value("${grpc.client.max-attempts:3}") int maxAttempts) {
        return new GrpcChannel(address, "budget.auth.v1.AuthService", timeoutMs, maxAttempts);
    }

    /** users:{id} — имя, email и цвет аватара; сбрасывается событием user.updated. */
    @Bean
    public RedisJsonCache userCache(StringRedisTemplate redis, ObjectMapper json,
                                    @Value("${app.cache.store:redis}") String store,
                                    @Value("${app.cache.users-ttl-seconds:600}") long ttlSeconds) {
        return "memory".equals(store)
                ? RedisJsonCache.inMemory(json, "users")
                : new RedisJsonCache(redis, json, "users", Duration.ofSeconds(ttlSeconds));
    }
}
