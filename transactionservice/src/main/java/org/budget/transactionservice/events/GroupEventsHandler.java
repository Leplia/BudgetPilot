package org.budget.transactionservice.events;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.transactionservice.model.RequestStatus;
import org.budget.transactionservice.repository.PlannedTransactionRepository;
import org.budget.transactionservice.repository.PurchaseRequestRepository;
import org.budget.transactionservice.repository.TransactionRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka-consumer событий groupservice. Обработчики идемпотентны: повторная доставка ничего не ломает.
 * Ошибка обработки: 2 повтора с паузой, затем запись уходит в топик .DLT (общий обработчик в common-lib).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GroupEventsHandler {
    private static final TypeReference<Map<String, String>> ROLES = new TypeReference<>() {
    };

    private final TransactionRepository transactionRepository;
    private final PurchaseRequestRepository requestRepository;
    private final PlannedTransactionRepository planRepository;
    private final RedisJsonCache roleCache;
    private final RedisJsonCache groupCache;

    /** group.deleted: удалить операции и запросы группы, сбросить кэш группы. */
    @Transactional
    @KafkaListener(topics = BudgetEvents.GROUP_DELETED, groupId = "transactionservice")
    public void onGroupDeleted(BudgetEvents.GroupDeleted event) {
        roleCache.evict(event.groupId().toString());
        groupCache.evict(event.groupId().toString());
        // Сначала операции: они ссылаются на запросы (request_id)
        int transactions = transactionRepository.deleteAllByGroupId(event.groupId());
        int requests = requestRepository.deleteAllByGroupId(event.groupId());
        int plans = planRepository.deleteAllByGroupId(event.groupId());
        log.info("Группа {} удалена: удалено операций {}, запросов {}, планов {}", event.groupId(), transactions,
                requests, plans);
    }

    /** group.updated: валюта, доходы или архив изменились — следующий запрос возьмёт настройки из groupservice. */
    @KafkaListener(topics = BudgetEvents.GROUP_UPDATED, groupId = "transactionservice")
    public void onGroupUpdated(BudgetEvents.GroupUpdated event) {
        groupCache.evict(event.groupId().toString());
        log.info("Настройки группы {} изменились: кэш сброшен", event.groupId());
    }

    /** group.member.removed: отменить pending-запросы ушедшего участника, забыть его роль. */
    @Transactional
    @KafkaListener(topics = BudgetEvents.GROUP_MEMBER_REMOVED, groupId = "transactionservice")
    public void onMemberRemoved(BudgetEvents.GroupMemberRemoved event) {
        forgetRole(event.groupId().toString(), event.userId().toString());
        int cancelled = requestRepository.deleteByGroupAndAuthorAndStatus(event.groupId(), event.userId(),
                RequestStatus.PENDING);
        log.info("Участник {} покинул группу {}: отменено запросов {}", event.userId(), event.groupId(), cancelled);
    }

    /** group.member.role_changed: следующая проверка прав возьмёт новую роль из groupservice. */
    @KafkaListener(topics = BudgetEvents.GROUP_MEMBER_ROLE_CHANGED, groupId = "transactionservice")
    public void onRoleChanged(BudgetEvents.GroupMemberRoleChanged event) {
        forgetRole(event.groupId().toString(), event.userId().toString());
        log.info("Роль участника {} в группе {} изменена на {}", event.userId(), event.groupId(), event.role());
    }

    private void forgetRole(String groupId, String userId) {
        roleCache.get(groupId, ROLES).ifPresent(roles -> {
            Map<String, String> updated = new HashMap<>(roles);
            if (updated.remove(userId) != null) {
                roleCache.put(groupId, updated);
            }
        });
    }
}
