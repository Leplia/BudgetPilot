package org.budget.transactionservice.client;

import org.budget.transactionservice.exception.ApiException;
import org.budget.transactionservice.model.TransactionType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Всё, что transactionservice нужно знать о группах. Данные живут в groupservice:
 * GET /internal/groups/{groupId}/members/{userId}, GET /internal/groups/{groupId},
 * GET /internal/users/{userId}/groups.
 */
public interface GroupClient {

    /** Бросает 403, если у пользователя в группе нет ни одной из ролей. */
    void requireRole(UUID groupId, UUID userId, GroupRole... allowed);

    /** Роль пользователя в группе; пусто, если неизвестна или пользователь не участник. */
    Optional<GroupRole> roleOf(UUID groupId, UUID userId);

    /** Группы, в которых состоит пользователь (для сводок по всем группам). */
    List<UUID> groupIdsOf(UUID userId);

    /** Настройки группы; пусто — groupservice не ответил (сводка тогда без валюты, проверки пропускаются). */
    Optional<GroupSettings> infoOf(UUID groupId);

    /** Валюта группы (ISO 4217). */
    default Optional<String> currencyOf(UUID groupId) {
        return infoOf(groupId).map(GroupSettings::currency);
    }

    /** Архивная группа только для чтения: 409 GROUP_ARCHIVED. */
    default void requireWritable(UUID groupId) {
        if (infoOf(groupId).map(GroupSettings::archived).orElse(false)) {
            throw ApiException.conflict("GROUP_ARCHIVED", "Группа в архиве — изменения недоступны");
        }
    }

    /** Запись операции или плана: группа не в архиве, а доход — только если у группы есть доходы. */
    default void requireAllowed(UUID groupId, TransactionType type) {
        Optional<GroupSettings> info = infoOf(groupId);
        if (info.map(GroupSettings::archived).orElse(false)) {
            throw ApiException.conflict("GROUP_ARCHIVED", "Группа в архиве — изменения недоступны");
        }
        if (type == TransactionType.INCOME && info.map(i -> !i.hasIncome()).orElse(false)) {
            throw ApiException.badRequest("INCOME_DISABLED", "В этой группе нет доходов — записывайте только траты");
        }
    }
}
