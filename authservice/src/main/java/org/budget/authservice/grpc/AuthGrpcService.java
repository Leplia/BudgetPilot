package org.budget.authservice.grpc;

import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.account.AccountDtos.UserResponse;
import org.budget.authservice.service.AccountService;
import org.budget.grpc.auth.AuthServiceGrpc;
import org.budget.grpc.auth.GetUsersByIdsRequest;
import org.budget.grpc.auth.GetUsersByIdsResponse;
import org.budget.grpc.auth.UserSummary;
import org.springframework.stereotype.Component;

import java.util.UUID;

import static org.budget.commonaudit.grpc.Grpc2Java.nullToEmpty;

/** gRPC-сервер authservice: адаптер между сообщениями .proto и сервисным слоем, бизнес-логики не содержит. */
@Component
@RequiredArgsConstructor
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {
    private final AccountService accountService;

    @Override
    public void getUsersByIds(GetUsersByIdsRequest request, StreamObserver<GetUsersByIdsResponse> observer) {
        var ids = request.getUserIdsList().stream().map(UUID::fromString).distinct().toList();
        GetUsersByIdsResponse.Builder response = GetUsersByIdsResponse.newBuilder();
        for (UserResponse u : accountService.findByIds(ids)) {
            response.addUsers(UserSummary.newBuilder()
                    .setId(u.id().toString())
                    .setFirstName(nullToEmpty(u.firstName()))
                    .setLastName(nullToEmpty(u.lastName()))
                    .setEmail(nullToEmpty(u.email()))
                    .setAvatarColor(nullToEmpty(u.avatarColor()))
                    .setBaseCurrency(nullToEmpty(u.baseCurrency())));
        }
        observer.onNext(response.build());
        observer.onCompleted();
    }
}
