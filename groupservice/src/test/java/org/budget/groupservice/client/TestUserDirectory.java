package org.budget.groupservice.client;

import org.budget.groupservice.dto.response.GroupResponses.UserSummary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Тестовая замена gRPC-клиента authservice (app.user-directory=test): карточек нет, поле user у участников null. */
@Component
@ConditionalOnProperty(name = "app.user-directory", havingValue = "test")
public class TestUserDirectory implements UserDirectory {
    @Override
    public Map<UUID, UserSummary> findByIds(Collection<UUID> userIds) {
        return Map.of();
    }

    @Override
    public Optional<String> baseCurrency(UUID userId) {
        return Optional.empty();
    }
}
