package org.budget.transactionservice.client;

import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.repository.PurchaseRequestRepository;
import org.budget.transactionservice.repository.TransactionRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Тестовая замена gRPC-клиента groupservice (app.group-client=test). В работе используется {@link GrpcGroupClient}.
 *
 * - Проверки ролей отключены: любой пользователь может выполнять любые действия.
 * - Все считаются взрослыми участниками: видят все запросы группы.
 * - «Мои группы» вычисляются по локальным данным: группы, где пользователь создавал операции или запросы.
 * - Настройки группы неизвестны (валюта null в /stats/overview), пока тест не задаст их через setInfo.
 */
@Component
@ConditionalOnProperty(name = "app.group-client", havingValue = "test")
@RequiredArgsConstructor
public class TestGroupClient implements GroupClient {
    private final TransactionRepository transactionRepository;
    private final PurchaseRequestRepository requestRepository;

    @Override
    public void requireRole(UUID groupId, UUID userId, GroupRole... allowed) {
        // разрешено всё
    }

    @Override
    public Optional<GroupRole> roleOf(UUID groupId, UUID userId) {
        return Optional.of(GroupRole.PARENT);
    }

    @Override
    public List<UUID> groupIdsOf(UUID userId) {
        Set<UUID> ids = new LinkedHashSet<>(transactionRepository.findGroupIdsByAuthor(userId));
        ids.addAll(requestRepository.findGroupIdsByAuthor(userId));
        return List.copyOf(ids);
    }

    /** Настройки групп для тестов (архив, группа без доходов); по умолчанию неизвестны. */
    private final Map<UUID, GroupSettings> infos = new ConcurrentHashMap<>();

    public void setInfo(UUID groupId, GroupSettings info) {
        infos.put(groupId, info);
    }

    public void clearInfos() {
        infos.clear();
    }

    @Override
    public Optional<GroupSettings> infoOf(UUID groupId) {
        return Optional.ofNullable(infos.get(groupId));
    }
}
