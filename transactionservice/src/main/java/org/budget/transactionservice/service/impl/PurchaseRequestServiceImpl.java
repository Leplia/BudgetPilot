package org.budget.transactionservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.transactionservice.client.GroupClient;
import org.budget.transactionservice.client.GroupRole;
import org.budget.transactionservice.dto.request.Requests.CreatePurchaseRequest;
import org.budget.transactionservice.dto.response.Responses.MySpendingResponse;
import org.budget.transactionservice.dto.response.Responses.PurchaseRequestResponse;
import org.budget.transactionservice.exception.ApiException;
import org.budget.transactionservice.model.*;
import org.budget.transactionservice.repository.CategoryRepository;
import org.budget.transactionservice.repository.PurchaseRequestRepository;
import org.budget.transactionservice.repository.TransactionRepository;
import org.budget.transactionservice.service.Months;
import org.budget.transactionservice.service.PurchaseRequestService;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseRequestServiceImpl implements PurchaseRequestService {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"));

    private final PurchaseRequestRepository requestRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final GroupClient groupClient;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseRequestResponse> listMine(UUID userId, RequestStatus status, UUID groupId) {
        if (groupId != null) {
            groupClient.requireRole(groupId, userId, GroupRole.values());
        }
        List<UUID> groupIds = groupId != null ? List.of(groupId) : groupClient.groupIdsOf(userId);
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return find(visibleIn(groupIds, userId), status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseRequestResponse> listForGroup(UUID groupId, UUID userId, RequestStatus status) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        return find(visibleIn(List.of(groupId), userId), status);
    }

    @Override
    public PurchaseRequestResponse create(UUID groupId, UUID userId, CreatePurchaseRequest request) {
        groupClient.requireRole(groupId, userId, GroupRole.CHILD);
        groupClient.requireWritable(groupId);

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> ApiException.badRequest("CATEGORY_NOT_FOUND", "Неизвестная категория"));
        if (category.getType() != TransactionType.EXPENSE) {
            throw ApiException.badRequest("CATEGORY_TYPE_MISMATCH", "Для запроса нужна категория расходов");
        }

        PurchaseRequest r = new PurchaseRequest();
        r.setGroupId(groupId);
        r.setAuthorId(userId);
        r.setTitle(request.title().trim());
        r.setAmount(request.amount());
        r.setCategoryId(category.getId());
        r.setComment(request.comment());
        r.setLink(request.link());
        r.setPriority(request.priority() != null ? request.priority() : RequestPriority.MEDIUM);
        r.setStatus(RequestStatus.PENDING);
        requestRepository.save(r);
        log.info("Запрос {} создан: группа {}, ребёнок {}, «{}» {}", r.getId(), groupId, userId, r.getTitle(), r.getAmount());
        return PurchaseRequestResponse.of(r);
    }

    @Override
    public PurchaseRequestResponse approve(UUID requestId, UUID reviewerId, String comment) {
        PurchaseRequest r = lockForReview(requestId, reviewerId);
        Instant now = clock.instant();
        markReviewed(r, RequestStatus.APPROVED, reviewerId, comment, now);

        // Расход создаётся в той же транзакции, что и смена статуса: либо оба изменения, либо ни одного
        Transaction expense = new Transaction();
        expense.setGroupId(r.getGroupId());
        expense.setType(TransactionType.EXPENSE);
        expense.setAmount(r.getAmount());
        expense.setCategoryId(r.getCategoryId());
        expense.setDescription(r.getTitle());
        expense.setAuthorId(reviewerId);
        expense.setDate(now);
        expense.setRequestId(r.getId());
        transactionRepository.save(expense);
        log.info("Запрос {} одобрен пользователем {}: создан расход {} на {}", r.getId(), reviewerId, expense.getId(),
                r.getAmount());
        return PurchaseRequestResponse.of(r);
    }

    @Override
    public PurchaseRequestResponse reject(UUID requestId, UUID reviewerId, String comment) {
        PurchaseRequest r = lockForReview(requestId, reviewerId);
        markReviewed(r, RequestStatus.REJECTED, reviewerId, comment, clock.instant());
        log.info("Запрос {} отклонён пользователем {}", r.getId(), reviewerId);
        return PurchaseRequestResponse.of(r);
    }

    @Override
    public void cancel(UUID requestId, UUID userId) {
        PurchaseRequest r = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Запрос не найден"));
        if (!r.getAuthorId().equals(userId)) {
            throw ApiException.forbidden("Отменить можно только свой запрос");
        }
        if (r.getStatus() != RequestStatus.PENDING) {
            throw ApiException.conflict("REQUEST_ALREADY_REVIEWED", "Запрос уже рассмотрен, отменить его нельзя");
        }
        requestRepository.delete(r);
    }

    @Override
    @Transactional(readOnly = true)
    public MySpendingResponse mySpending(UUID groupId, UUID userId, String month) {
        groupClient.requireRole(groupId, userId, GroupRole.CHILD);
        YearMonth ym = Months.parseOrCurrent(month, clock);
        BigDecimal spent = requestRepository.sumReviewedBetween(groupId, userId, RequestStatus.APPROVED,
                Months.start(ym), Months.end(ym));
        return new MySpendingResponse(ym.toString(), spent.setScale(2, RoundingMode.HALF_UP));
    }

    // ------------------------------------------------------------ helpers

    private PurchaseRequest lockForReview(UUID requestId, UUID reviewerId) {
        PurchaseRequest r = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Запрос не найден"));
        groupClient.requireRole(r.getGroupId(), reviewerId, GroupRole.LEADER, GroupRole.PARENT);
        groupClient.requireWritable(r.getGroupId());
        if (r.getAuthorId().equals(reviewerId)) {
            throw ApiException.forbidden("Нельзя рассматривать собственный запрос");
        }
        if (r.getStatus() != RequestStatus.PENDING) {
            throw ApiException.conflict("REQUEST_ALREADY_REVIEWED", "Запрос уже рассмотрен");
        }
        return r;
    }

    private static void markReviewed(PurchaseRequest r, RequestStatus status, UUID reviewerId, String comment,
                                     Instant at) {
        r.setStatus(status);
        r.setReviewedBy(reviewerId);
        r.setReviewedAt(at);
        r.setReviewComment(comment);
    }

    /** Взрослые видят все запросы группы, ребёнок — только свои, не участник — ничего. */
    private Specification<PurchaseRequest> visibleIn(List<UUID> groupIds, UUID userId) {
        List<UUID> fullAccess = new ArrayList<>();
        List<UUID> ownOnly = new ArrayList<>();
        for (UUID groupId : groupIds) {
            groupClient.roleOf(groupId, userId)
                    .ifPresent(role -> (role == GroupRole.CHILD ? ownOnly : fullAccess).add(groupId));
        }
        return (root, query, cb) -> {
            var all = fullAccess.isEmpty() ? cb.disjunction() : root.get("groupId").in(fullAccess);
            var own = ownOnly.isEmpty() ? cb.disjunction()
                    : cb.and(root.get("groupId").in(ownOnly), cb.equal(root.get("authorId"), userId));
            return cb.or(all, own);
        };
    }

    private List<PurchaseRequestResponse> find(Specification<PurchaseRequest> spec, RequestStatus status) {
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return requestRepository.findAll(spec, NEWEST_FIRST).stream().map(PurchaseRequestResponse::of).toList();
    }
}
