package org.budget.transactionservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.commonaudit.cache.RedisJsonCache;
import org.budget.transactionservice.client.GroupClient;
import org.budget.transactionservice.client.GroupRole;
import org.budget.transactionservice.dto.request.Requests.CreateTransactionRequest;
import org.budget.transactionservice.dto.response.Responses.CategoryResponse;
import org.budget.transactionservice.dto.response.Responses.PageResponse;
import org.budget.transactionservice.dto.response.Responses.TransactionResponse;
import org.budget.transactionservice.exception.ApiException;
import org.budget.transactionservice.model.Category;
import org.budget.transactionservice.model.Transaction;
import org.budget.transactionservice.repository.CategoryRepository;
import org.budget.transactionservice.repository.TransactionRepository;
import org.budget.transactionservice.service.TransactionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TransactionServiceImpl implements TransactionService {
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_RECENT = 50;
    /** Допуск на рассинхрон часов клиента и сервера при проверке «дата не в будущем». */
    private static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(5);
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("createdAt"));

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final GroupClient groupClient;
    private final RedisJsonCache categoryCache;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        // Справочник меняется только миграциями — читаем из кэша Redis, при промахе из БД
        return categoryCache.getOrLoad("all", new TypeReference<List<CategoryResponse>>() {
                },
                () -> categoryRepository.findAllByOrderBySortOrderAsc().stream().map(CategoryResponse::of).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> list(UUID groupId, UUID userId, Filter filter, int page, int size) {
        groupClient.requireRole(groupId, userId, GroupRole.values());

        int pageNumber = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Transaction> result = transactionRepository.findAll(buildSpec(groupId, filter),
                PageRequest.of(pageNumber - 1, pageSize, NEWEST_FIRST));

        List<TransactionResponse> items = result.getContent().stream().map(TransactionResponse::of).toList();
        return new PageResponse<>(items, result.getTotalElements(), pageNumber, pageSize);
    }

    @Override
    public TransactionResponse create(UUID groupId, UUID userId, CreateTransactionRequest request) {
        groupClient.requireRole(groupId, userId, GroupRole.LEADER, GroupRole.PARENT);
        groupClient.requireAllowed(groupId, request.type());

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> ApiException.badRequest("CATEGORY_NOT_FOUND", "Неизвестная категория"));
        if (category.getType() != request.type()) {
            throw ApiException.badRequest("CATEGORY_TYPE_MISMATCH", "Категория не подходит для этого типа операции");
        }

        Instant now = clock.instant();
        Instant date = request.date() != null ? request.date() : now;
        if (date.isAfter(now.plus(FUTURE_TOLERANCE))) {
            throw ApiException.badRequest("DATE_IN_FUTURE", "Дата операции не может быть в будущем");
        }

        Transaction t = new Transaction();
        t.setGroupId(groupId);
        t.setType(request.type());
        t.setAmount(request.amount());
        t.setCategoryId(category.getId());
        t.setDescription(request.description());
        t.setAuthorId(userId);
        t.setDate(date);
        transactionRepository.save(t);
        log.info("Операция {} создана: группа {}, автор {}, {} {} ({})", t.getId(), groupId, userId, t.getType(),
                t.getAmount(), t.getCategoryId());
        return TransactionResponse.of(t);
    }

    @Override
    public void delete(UUID transactionId, UUID userId) {
        Transaction t = transactionRepository.findById(transactionId)
                .orElseThrow(() -> ApiException.notFound("TRANSACTION_NOT_FOUND", "Операция не найдена"));
        groupClient.requireRole(t.getGroupId(), userId, GroupRole.LEADER, GroupRole.PARENT);
        groupClient.requireWritable(t.getGroupId());
        transactionRepository.delete(t);
        log.info("Операция {} удалена пользователем {}", transactionId, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionResponse> recent(UUID userId, int limit) {
        List<UUID> groupIds = groupClient.groupIdsOf(userId);
        if (groupIds.isEmpty()) {
            return List.of();
        }
        int count = Math.min(Math.max(limit, 1), MAX_RECENT);
        return transactionRepository.findByGroupIdIn(groupIds, PageRequest.of(0, count, NEWEST_FIRST)).stream()
                .map(TransactionResponse::of)
                .toList();
    }

    private Specification<Transaction> buildSpec(UUID groupId, Filter filter) {
        Specification<Transaction> spec = (root, query, cb) -> cb.equal(root.get("groupId"), groupId);
        if (filter == null) {
            return spec;
        }
        if (filter.type() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("type"), filter.type()));
        }
        if (filter.categoryId() != null && !filter.categoryId().isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("categoryId"), filter.categoryId()));
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            String pattern = "%" + escapeLike(filter.search().trim().toLowerCase(Locale.ROOT)) + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.<String>get("description")), pattern, '\\'));
        }
        if (filter.from() != null) {
            Instant from = filter.from().atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.<Instant>get("date"), from));
        }
        if (filter.to() != null) {
            Instant toExclusive = filter.to().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((root, query, cb) -> cb.lessThan(root.<Instant>get("date"), toExclusive));
        }
        return spec;
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
