package org.budget.groupservice.integration;

import com.jayway.jsonpath.JsonPath;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.budget.grpc.group.CheckMembershipRequest;
import org.budget.grpc.group.GroupServiceGrpc;
import org.budget.grpc.group.MembershipResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Полный Spring-контекст, реальный Postgres (профиль "test"), HTTP через MockMvc.
 * Каждый тест в транзакции с откатом, поэтому база остаётся чистой.
 * Пользователь передаётся заголовком X-User-Id, как это делает gateway.
 * gRPC-сервер работает внутри JVM (in-process) в потоке теста, поэтому видит данные его транзакции.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
abstract class AbstractGroupIntegrationTest {
    protected static final String USER_HEADER = "X-User-Id";

    protected final UUID leader = UUID.randomUUID();
    protected final UUID parent = UUID.randomUUID();
    protected final UUID child = UUID.randomUUID();

    @Autowired
    private WebApplicationContext context;

    protected MockMvc mockMvc;
    private ManagedChannel grpcChannel;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        grpcChannel = InProcessChannelBuilder.forName("groupservice-test").directExecutor().build();
    }

    @AfterEach
    void closeGrpc() {
        grpcChannel.shutdownNow();
    }

    /** gRPC-клиент groupservice, как у transactionservice и authservice. */
    protected GroupServiceGrpc.GroupServiceBlockingStub grpc() {
        return GroupServiceGrpc.newBlockingStub(grpcChannel);
    }

    protected MembershipResponse membership(UUID groupId, UUID userId) {
        return grpc().checkMembership(CheckMembershipRequest.newBuilder()
                .setGroupId(groupId.toString()).setUserId(userId.toString()).build());
    }

    /** Вызов должен завершиться ошибкой gRPC с этим кодом. */
    protected void assertGrpcError(Supplier<?> call, Status.Code code) {
        assertThatThrownBy(call::get)
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getStatus().getCode()).isEqualTo(code));
    }

    protected ResultActions createGroupRaw(UUID userId, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/groups").header(USER_HEADER, userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","description":"Семейный бюджет","icon":"🏠","currency":"RUB"}
                        """.formatted(name)));
    }

    /** Создаёт группу и возвращает её id. */
    protected UUID createGroup(UUID userId, String name) throws Exception {
        String body = createGroupRaw(userId, name).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    protected String inviteCode(UUID groupId, UUID viewer) throws Exception {
        String body = mockMvc.perform(get("/api/v1/groups/{id}", groupId).header(USER_HEADER, viewer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.inviteCode");
    }

    protected ResultActions join(UUID userId, String code) throws Exception {
        return mockMvc.perform(post("/api/v1/groups/join").header(USER_HEADER, userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\"}".formatted(code)));
    }

    protected ResultActions patchMember(UUID groupId, UUID actor, UUID member, String json) throws Exception {
        return mockMvc.perform(patch("/api/v1/groups/{g}/members/{u}", groupId, member).header(USER_HEADER, actor)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Группа лидера, в которую по коду вступили parent (повышен до parent) и child. */
    protected UUID familyGroup() throws Exception {
        UUID groupId = createGroup(leader, "Семья");
        String code = inviteCode(groupId, leader);
        join(parent, code).andExpect(status().isOk());
        join(child, code).andExpect(status().isOk());
        patchMember(groupId, leader, parent, "{\"role\":\"parent\"}").andExpect(status().isOk());
        return groupId;
    }
}
