package org.budget.authservice.client;

import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.commonaudit.grpc.GrpcErrors;
import org.budget.grpc.group.GroupServiceGrpc;
import org.budget.grpc.group.Role;
import org.budget.grpc.group.UserRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * gRPC-клиент groupservice: ListUserMemberships. Timeout и retry задаёт {@link GrpcChannel};
 * если groupservice недоступен, удаление аккаунта не выполняется (503), данные не меняются.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.group-client", havingValue = "grpc", matchIfMissing = true)
public class GroupGrpcMembershipClient implements GroupMembershipClient {
    private final GrpcChannel groupServiceChannel;

    @Override
    public boolean isLeaderAnywhere(UUID userId) {
        try {
            return GroupServiceGrpc.newBlockingStub(groupServiceChannel.get())
                    .withDeadlineAfter(groupServiceChannel.timeoutMs(), TimeUnit.MILLISECONDS)
                    .listUserMemberships(UserRequest.newBuilder().setUserId(userId.toString()).build())
                    .getMembershipsList().stream()
                    .anyMatch(m -> m.getRole() == Role.LEADER && !m.getPersonal()); // личный счёт удалится вместе с аккаунтом
        } catch (StatusRuntimeException e) {
            throw GrpcErrors.toBusiness(e, "групп");
        }
    }
}
