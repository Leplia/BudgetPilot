package org.budget.groupservice.client;

import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.grpc.auth.AuthServiceGrpc;
import org.budget.grpc.auth.GetUsersByIdsRequest;
import org.budget.groupservice.dto.response.GroupResponses.UserSummary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.budget.commonaudit.grpc.Grpc2Java.emptyToNull;

/**
 * Карточки участников из authservice по gRPC (GetUsersByIds) с кэшем в Redis.
 * Сначала берутся карточки из кэша, по gRPC запрашиваются только недостающие.
 * Если authservice недоступен после повторов, группа отдаётся без имён этих участников.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.user-directory", havingValue = "grpc", matchIfMissing = true)
public class AuthGrpcUserDirectory implements UserDirectory {
    private final GrpcChannel authServiceChannel;
    private final RedisJsonCache userCache;

    @Override
    public Map<UUID, UserSummary> findByIds(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, UserSummary> result = new HashMap<>();
        List<String> missing = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(userIds)) {
            userCache.get(id.toString(), UserSummary.class)
                    .ifPresentOrElse(u -> result.put(id, u), () -> missing.add(id.toString()));
        }
        if (missing.isEmpty()) {
            return result;
        }
        try {
            var response = AuthServiceGrpc.newBlockingStub(authServiceChannel.get())
                    .withDeadlineAfter(authServiceChannel.timeoutMs(), TimeUnit.MILLISECONDS)
                    .getUsersByIds(GetUsersByIdsRequest.newBuilder().addAllUserIds(missing).build());
            response.getUsersList().forEach(u -> {
                UserSummary summary = new UserSummary(emptyToNull(u.getFirstName()), emptyToNull(u.getLastName()),
                        emptyToNull(u.getEmail()), emptyToNull(u.getAvatarColor()));
                result.put(UUID.fromString(u.getId()), summary);
                userCache.put(u.getId(), summary);
            });
        } catch (StatusRuntimeException e) {
            log.warn("authservice недоступен ({}), участники без имён: {}", e.getStatus().getCode(), missing);
        }
        return result;
    }

    @Override
    public Optional<String> baseCurrency(UUID userId) {
        try {
            var response = AuthServiceGrpc.newBlockingStub(authServiceChannel.get())
                    .withDeadlineAfter(authServiceChannel.timeoutMs(), TimeUnit.MILLISECONDS)
                    .getUsersByIds(GetUsersByIdsRequest.newBuilder().addUserIds(userId.toString()).build());
            return response.getUsersList().stream().findFirst()
                    .map(u -> emptyToNull(u.getBaseCurrency()));
        } catch (StatusRuntimeException e) {
            log.warn("authservice недоступен ({}), валюта личного счёта по умолчанию", e.getStatus().getCode());
            return Optional.empty();
        }
    }
}
