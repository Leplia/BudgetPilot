package org.budget.authservice.integration;

import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.budget.grpc.auth.AuthServiceGrpc;
import org.budget.grpc.auth.GetUsersByIdsRequest;
import org.budget.grpc.auth.UserSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/** ЛР6: gRPC-сервер authservice (in-process), метод GetUsersByIds, которым пользуется groupservice. */
class AuthGrpcIntegrationTest extends AbstractIntegrationTest {
    private final ManagedChannel channel = InProcessChannelBuilder.forName("authservice-test").directExecutor().build();
    private final AuthServiceGrpc.AuthServiceBlockingStub stub = AuthServiceGrpc.newBlockingStub(channel);

    @AfterEach
    void close() {
        channel.shutdownNow();
    }

    @Test
    @DisplayName("GetUsersByIds: карточки найденных пользователей, неизвестные id пропускаются")
    void getUsersByIds() throws Exception {
        registerDefault(false);
        register("jane", "jane@test.local", false);
        flushAndClear();
        UUID john = credentialId();
        UUID jane = authRepository.findByLogin("jane").orElseThrow().getId();

        var response = stub.getUsersByIds(GetUsersByIdsRequest.newBuilder()
                .addUserIds(john.toString()).addUserIds(jane.toString()).addUserIds(UUID.randomUUID().toString())
                .build());

        assertThat(response.getUsersList())
                .extracting(UserSummary::getId, UserSummary::getEmail, UserSummary::getFirstName)
                .containsExactlyInAnyOrder(tuple(john.toString(), EMAIL, "John"),
                        tuple(jane.toString(), "jane@test.local", "John"));
    }

    @Test
    @DisplayName("GetUsersByIds: некорректный id -> INVALID_ARGUMENT")
    void getUsersByIds_invalidId() {
        assertThatThrownBy(() -> stub.getUsersByIds(GetUsersByIdsRequest.newBuilder().addUserIds("oops").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }
}
