package org.budget.transactionservice.client;

import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.error.BusinessException;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.grpc.group.*;
import org.budget.transactionservice.exception.ApiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ЛР6–7: gRPC-клиент groupservice против настоящего gRPC-сервера внутри JVM (in-process).
 * Проверяются отображение ответов и ошибок, кэш ролей, повторы при UNAVAILABLE и timeout (deadline).
 */
class GrpcGroupClientTest {
    private static final UUID GROUP = UUID.fromString("1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d");
    private static final UUID CHILD = UUID.fromString("9f8e7d6c-5b4a-4321-8fed-cba987654321");
    private static final UUID STRANGER = UUID.randomUUID();

    /** Поведение тестового groupservice: сколько раз ответить UNAVAILABLE и сколько «думать». */
    private final AtomicInteger calls = new AtomicInteger();
    private volatile int failuresBeforeSuccess;
    private volatile long delayMs;

    private Server server;
    private String serverName;
    private final java.util.List<GrpcChannel> channels = new java.util.ArrayList<>();
    private GrpcGroupClient client;

    private final GroupServiceGrpc.GroupServiceImplBase fakeGroupService = new GroupServiceGrpc.GroupServiceImplBase() {
        @Override
        public void checkMembership(CheckMembershipRequest request, StreamObserver<MembershipResponse> observer) {
            if (!respondFailureIfNeeded(observer)) {
                return;
            }
            if (request.getUserId().equals(CHILD.toString())) {
                observer.onNext(MembershipResponse.newBuilder().setRole(Role.CHILD).setMonthlyLimit("50.00").build());
                observer.onCompleted();
            } else {
                observer.onError(Status.NOT_FOUND.withDescription("Пользователь не состоит в группе").asRuntimeException());
            }
        }

        @Override
        public void getGroupInfo(GetGroupInfoRequest request, StreamObserver<GroupInfo> observer) {
            if (respondFailureIfNeeded(observer)) {
                observer.onNext(GroupInfo.newBuilder().setId(request.getGroupId()).setCurrency("BYN").build());
                observer.onCompleted();
            }
        }

        @Override
        public void listUserGroupIds(UserRequest request, StreamObserver<GroupIdList> observer) {
            if (respondFailureIfNeeded(observer)) {
                observer.onNext(GroupIdList.newBuilder().addGroupIds(GROUP.toString()).build());
                observer.onCompleted();
            }
        }
    };

    /** false — уже ответили ошибкой UNAVAILABLE. */
    private boolean respondFailureIfNeeded(StreamObserver<?> observer) {
        int call = calls.incrementAndGet();
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (call <= failuresBeforeSuccess) {
            observer.onError(Status.UNAVAILABLE.withDescription("groupservice перезапускается").asRuntimeException());
            return false;
        }
        return true;
    }

    @BeforeEach
    void start() throws Exception {
        serverName = "group-test-" + UUID.randomUUID();
        server = InProcessServerBuilder.forName(serverName).addService(fakeGroupService).build().start();
        client = clientWithTimeout(2000);
    }

    /** Клиент как в приложении: deadline на весь вызов (вместе с повторами), до 3 попыток. */
    private GrpcGroupClient clientWithTimeout(long timeoutMs) {
        GrpcChannel channel = new GrpcChannel(GrpcChannel.IN_PROCESS + serverName, "budget.group.v1.GroupService",
                timeoutMs, 3);
        channels.add(channel);
        JsonMapper json = JsonMapper.builder().build();
        return new GrpcGroupClient(channel, RedisJsonCache.inMemory(json, "roles"), RedisJsonCache.inMemory(json, "groups"));
    }

    @AfterEach
    void stop() throws Exception {
        for (GrpcChannel channel : channels) {
            channel.destroy();
        }
        server.shutdownNow();
    }

    @Test
    @DisplayName("CheckMembership: роль участника; повторная проверка берётся из кэша без вызова groupservice")
    void roleOf_cached() {
        assertThat(client.roleOf(GROUP, CHILD)).contains(GroupRole.CHILD);
        assertThat(client.roleOf(GROUP, CHILD)).contains(GroupRole.CHILD);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("NOT_FOUND от groupservice: не участник → пусто, requireRole → 403")
    void notMember() {
        assertThat(client.roleOf(GROUP, STRANGER)).isEmpty();
        assertThatThrownBy(() -> client.requireRole(GROUP, STRANGER, GroupRole.values()))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.httpStatus()).isEqualTo(403));
    }

    @Test
    @DisplayName("Роль не подходит для операции → 403 FORBIDDEN")
    void wrongRole() {
        assertThatThrownBy(() -> client.requireRole(GROUP, CHILD, GroupRole.LEADER, GroupRole.PARENT))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.httpStatus()).isEqualTo(403);
                    assertThat(e.code()).isEqualTo("FORBIDDEN");
                });
    }

    @Test
    @DisplayName("Retry: два ответа UNAVAILABLE, третья попытка успешна")
    void retryThenSuccess() {
        failuresBeforeSuccess = 2;

        assertThat(client.groupIdsOf(CHILD)).containsExactly(GROUP);
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("Retry ограничен: после 3 попыток UNAVAILABLE → 503 SERVICE_UNAVAILABLE")
    void retryExhausted() {
        failuresBeforeSuccess = Integer.MAX_VALUE;

        assertThatThrownBy(() -> client.groupIdsOf(CHILD))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.httpStatus()).isEqualTo(503);
                    assertThat(e.code()).isEqualTo("SERVICE_UNAVAILABLE");
                });
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("После сбоя канал сбрасывается: когда groupservice снова доступен, следующий вызов проходит сразу")
    void recoversAfterOutage() {
        failuresBeforeSuccess = 3; // все три попытки первого вызова — UNAVAILABLE

        assertThatThrownBy(() -> client.groupIdsOf(CHILD)).isInstanceOf(BusinessException.class);
        assertThat(client.groupIdsOf(CHILD)).containsExactly(GROUP);
        assertThat(calls.get()).isEqualTo(4);
    }

    @Test
    @DisplayName("Timeout: groupservice отвечает дольше deadline (300 мс) → 503, без повторов")
    void deadlineExceeded() {
        delayMs = 1000;
        GrpcGroupClient impatient = clientWithTimeout(300);

        long started = System.nanoTime();
        assertThatThrownBy(() -> impatient.roleOf(GROUP, CHILD))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.httpStatus()).isEqualTo(503));
        assertThat((System.nanoTime() - started) / 1_000_000).isLessThan(900);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Валюта группы: при недоступности groupservice сводка строится без валюты")
    void currency_degradesGracefully() {
        assertThat(client.currencyOf(GROUP)).contains("BYN");
        failuresBeforeSuccess = Integer.MAX_VALUE;
        calls.set(0);
        assertThat(client.currencyOf(UUID.randomUUID())).isEmpty();
    }
}
