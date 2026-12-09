package org.budget.groupservice.grpc;

import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import org.budget.grpc.group.*;
import org.budget.groupservice.dto.response.GroupResponses.InternalGroupResponse;
import org.budget.groupservice.model.GroupRole;
import org.budget.groupservice.service.GroupService;
import org.springframework.stereotype.Component;

import java.util.UUID;

import static org.budget.commonaudit.grpc.Grpc2Java.str;
import static org.budget.commonaudit.grpc.Grpc2Java.uuid;

/**
 * gRPC-сервер groupservice (контракт group.proto). Принимает запросы transactionservice и authservice
 * и вызывает сервисный слой. Ошибки (ApiException) переводит в Status общий GrpcServerInterceptor.
 */
@Component
@RequiredArgsConstructor
public class GroupGrpcService extends GroupServiceGrpc.GroupServiceImplBase {
    private final GroupService groupService;

    @Override
    public void checkMembership(CheckMembershipRequest request, StreamObserver<MembershipResponse> observer) {
        var m = groupService.membership(uuid(request.getGroupId()), uuid(request.getUserId()));
        MembershipResponse.Builder response = MembershipResponse.newBuilder().setRole(toProto(m.role()));
        if (m.monthlyLimit() != null) {
            response.setMonthlyLimit(str(m.monthlyLimit()));
        }
        observer.onNext(response.build());
        observer.onCompleted();
    }

    @Override
    public void getGroupInfo(GetGroupInfoRequest request, StreamObserver<GroupInfo> observer) {
        InternalGroupResponse g = groupService.internalGroup(uuid(request.getGroupId()));
        observer.onNext(GroupInfo.newBuilder()
                .setId(str(g.id()))
                .setName(g.name() == null ? "" : g.name())
                .setCurrency(g.currency())
                .setOwnerId(g.ownerId() == null ? "" : str(g.ownerId()))
                .setHasIncome(g.hasIncome())
                .setArchived(g.archived())
                .setPersonal(g.personal())
                .build());
        observer.onCompleted();
    }

    @Override
    public void listUserGroupIds(UserRequest request, StreamObserver<GroupIdList> observer) {
        GroupIdList.Builder response = GroupIdList.newBuilder();
        groupService.groupIdsOfUser(uuid(request.getUserId())).forEach(id -> response.addGroupIds(str(id)));
        observer.onNext(response.build());
        observer.onCompleted();
    }

    @Override
    public void listUserMemberships(UserRequest request, StreamObserver<MembershipList> observer) {
        MembershipList.Builder response = MembershipList.newBuilder();
        groupService.membershipsOfUser(uuid(request.getUserId())).forEach(m -> response.addMemberships(
                UserMembership.newBuilder().setGroupId(str(m.groupId())).setRole(toProto(m.role())).setPersonal(m.personal())));
        observer.onNext(response.build());
        observer.onCompleted();
    }

    private static Role toProto(GroupRole role) {
        return switch (role) {
            case LEADER -> Role.LEADER;
            case PARENT -> Role.PARENT;
            case CHILD -> Role.CHILD;
        };
    }
}
