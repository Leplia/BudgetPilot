package org.budget.transactionservice.client;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import lombok.extern.slf4j.Slf4j;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.commonaudit.grpc.GrpcErrors;
import org.budget.grpc.group.*;
import org.budget.transactionservice.exception.ApiException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * gRPC-клиент groupservice (контракт group.proto). Роль участника — главная проверка прав transactionservice.
 * <ul>
 *   <li>каждый вызов с deadline {@code grpc.client.timeout-ms}; при UNAVAILABLE канал повторяет вызов
 *       ограниченное число раз ({@code grpc.client.max-attempts});</li>
 *   <li>если groupservice так и не ответил — 503 SERVICE_UNAVAILABLE, операция не выполняется;</li>
 *   <li>роли кешируются в Redis на короткое время и сбрасываются событиями Kafka group.*.</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.group-client", havingValue = "grpc", matchIfMissing = true)
public class GrpcGroupClient implements GroupClient {
    private static final TypeReference<Map<String, String>> ROLES = new TypeReference<>() {
    };

    private final GrpcChannel channel;
    private final RedisJsonCache roleCache;
    private final RedisJsonCache groupCache;

    public GrpcGroupClient(GrpcChannel groupServiceChannel, RedisJsonCache roleCache, RedisJsonCache groupCache) {
        this.channel = groupServiceChannel;
        this.roleCache = roleCache;
        this.groupCache = groupCache;
    }

    @Override
    public void requireRole(UUID groupId, UUID userId, GroupRole... allowed) {
        GroupRole role = roleOf(groupId, userId)
                .orElseThrow(() -> ApiException.forbidden("Вы не состоите в этой группе"));
        if (!Arrays.asList(allowed).contains(role)) {
            log.info("Отказ в доступе: пользователь {} с ролью {} в группе {}, нужна одна из {}",
                    userId, role, groupId, Arrays.toString(allowed));
            throw ApiException.forbidden("Недостаточно прав для этого действия");
        }
    }

    @Override
    public Optional<GroupRole> roleOf(UUID groupId, UUID userId) {
        Map<String, String> cached = roleCache.get(groupId.toString(), ROLES).orElse(Map.of());
        String role = cached.get(userId.toString());
        if (role != null) {
            return Optional.of(GroupRole.valueOf(role));
        }
        try {
            MembershipResponse m = stub().checkMembership(CheckMembershipRequest.newBuilder()
                    .setGroupId(groupId.toString()).setUserId(userId.toString()).build());
            GroupRole result = GroupRole.valueOf(m.getRole().name());
            Map<String, String> updated = new HashMap<>(cached);
            updated.put(userId.toString(), result.name());
            roleCache.put(groupId.toString(), updated);
            return Optional.of(result);
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                return Optional.empty(); // не участник или группы нет
            }
            throw failure(e);
        }
    }

    @Override
    public List<UUID> groupIdsOf(UUID userId) {
        try {
            return stub().listUserGroupIds(UserRequest.newBuilder().setUserId(userId.toString()).build())
                    .getGroupIdsList().stream().map(UUID::fromString).toList();
        } catch (StatusRuntimeException e) {
            throw failure(e);
        }
    }

    @Override
    public Optional<GroupSettings> infoOf(UUID groupId) {
        Optional<GroupSettings> cached = groupCache.get(groupId.toString(), GroupSettings.class);
        if (cached.isPresent()) {
            return cached;
        }
        try {
            var g = stub().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(groupId.toString()).build());
            GroupSettings info = new GroupSettings(g.getCurrency(), g.getHasIncome(), g.getArchived(), g.getPersonal());
            groupCache.put(groupId.toString(), info);
            return Optional.of(info);
        } catch (StatusRuntimeException e) {
            // Сводка всё равно нужна: без валюты фронт покажет сумму в валюте по умолчанию
            log.warn("Не удалось получить настройки группы {}: {}", groupId, e.getStatus().getCode());
            return Optional.empty();
        }
    }

    private GroupServiceGrpc.GroupServiceBlockingStub stub() {
        return GroupServiceGrpc.newBlockingStub(channel.get())
                .withDeadlineAfter(channel.timeoutMs(), TimeUnit.MILLISECONDS);
    }

    private static RuntimeException failure(StatusRuntimeException e) {
        log.error("Вызов groupservice не выполнен: {} {}", e.getStatus().getCode(), e.getStatus().getDescription());
        return GrpcErrors.toBusiness(e, "групп");
    }
}
