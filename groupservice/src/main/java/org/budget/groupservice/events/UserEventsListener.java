package org.budget.groupservice.events;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.groupservice.service.GroupService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Kafka-consumer событий authservice.
 * user.registered — создаётся личный счёт; user.deleted — пользователь удаляется из всех групп;
 * user.updated — сброс его карточки в кэше.
 * Ошибка обработки: повторы с паузой, затем запись уходит в топик .DLT (общий обработчик в common-lib).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventsListener {
    private final GroupService groupService;
    private final RedisJsonCache userCache;

    @KafkaListener(topics = BudgetEvents.USER_DELETED, groupId = "groupservice")
    public void onUserDeleted(BudgetEvents.UserDeleted event) {
        log.info("Пользователь {} удалён: исключаю из групп", event.userId());
        groupService.removeUserEverywhere(event.userId());
        userCache.evict(event.userId().toString());
    }

    @KafkaListener(topics = BudgetEvents.USER_REGISTERED, groupId = "groupservice")
    public void onUserRegistered(BudgetEvents.UserRegistered event) {
        log.info("Новый пользователь {}: создаю личный счёт", event.userId());
        groupService.ensurePersonalGroup(event.userId(), event.baseCurrency());
    }

    @KafkaListener(topics = BudgetEvents.USER_UPDATED, groupId = "groupservice")
    public void onUserUpdated(BudgetEvents.UserUpdated event) {
        userCache.evict(event.userId().toString());
    }
}
