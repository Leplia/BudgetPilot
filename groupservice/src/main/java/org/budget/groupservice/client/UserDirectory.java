package org.budget.groupservice.client;

import org.budget.groupservice.dto.response.GroupResponses.UserSummary;

import java.util.Optional;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Имена и аватары пользователей из authservice (GET /internal/users?ids=...).
 * Нужны, чтобы фронт показывал участников по именам.
 */
public interface UserDirectory {
    Map<UUID, UserSummary> findByIds(Collection<UUID> userIds);

    /** Базовая валюта пользователя для личного счёта; пусто — authservice недоступен или пользователь не найден. */
    Optional<String> baseCurrency(UUID userId);
}
