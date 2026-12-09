package org.budget.authservice.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Тестовая замена gRPC-клиента groupservice: лидеров задаёт сам тест. */
@Component
@ConditionalOnProperty(name = "app.group-client", havingValue = "test")
public class TestGroupMembershipClient implements GroupMembershipClient {
    private final Set<UUID> leaders = new HashSet<>();

    @Override
    public boolean isLeaderAnywhere(UUID userId) {
        return leaders.contains(userId);
    }

    public void makeLeader(UUID userId) {
        leaders.add(userId);
    }

    public void reset() {
        leaders.clear();
    }
}
