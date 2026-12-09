package org.budget.transactionservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.transactionservice.client.GroupClient;
import org.budget.transactionservice.client.GroupRole;
import org.budget.transactionservice.dto.request.Requests.CompletePlanRequest;
import org.budget.transactionservice.dto.request.Requests.CreatePlanRequest;
import org.budget.transactionservice.dto.request.Requests.CreateTransactionRequest;
import org.budget.transactionservice.dto.request.Requests.UpdatePlanRequest;
import org.budget.transactionservice.dto.response.Responses.PlanCompletion;
import org.budget.transactionservice.dto.response.Responses.PlanResponse;
import org.budget.transactionservice.dto.response.Responses.TransactionResponse;
import org.budget.transactionservice.exception.ApiException;
import org.budget.transactionservice.model.Category;
import org.budget.transactionservice.model.PlanRepeat;
import org.budget.transactionservice.model.PlannedTransaction;
import org.budget.transactionservice.model.TransactionType;
import org.budget.transactionservice.repository.CategoryRepository;
import org.budget.transactionservice.repository.PlannedTransactionRepository;
import org.budget.transactionservice.service.PlanService;
import org.budget.transactionservice.service.TransactionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PlanServiceImpl implements PlanService {
    private final PlannedTransactionRepository planRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionService transactionService;
    private final GroupClient groupClient;

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> listForGroup(UUID groupId, UUID userId) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        return planRepository.findByGroupIdOrderByNextDateAsc(groupId).stream().map(PlanResponse::of).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> listMine(UUID userId) {
        List<UUID> groupIds = groupClient.groupIdsOf(userId);
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return planRepository.findByGroupIdInOrderByNextDateAsc(groupIds).stream().map(PlanResponse::of).toList();
    }

    @Override
    public PlanResponse create(UUID groupId, UUID userId, CreatePlanRequest request) {
        groupClient.requireRole(groupId, userId, GroupRole.LEADER, GroupRole.PARENT);
        groupClient.requireAllowed(groupId, request.type());
        requireCategory(request.categoryId(), request.type());

        PlannedTransaction p = new PlannedTransaction();
        p.setGroupId(groupId);
        p.setAuthorId(userId);
        p.setTitle(request.title().trim());
        p.setType(request.type());
        p.setAmount(request.amount());
        p.setCategoryId(request.categoryId());
        p.setRepeat(request.repeat() == null ? PlanRepeat.NONE : request.repeat());
        setDate(p, request.date());
        planRepository.save(p);
        log.info("План {} создан: группа {}, {} {} {} с {}", p.getId(), groupId, p.getRepeat(), p.getType(),
                p.getAmount(), p.getNextDate());
        return PlanResponse.of(p);
    }

    @Override
    public PlanResponse update(UUID planId, UUID userId, UpdatePlanRequest request) {
        PlannedTransaction p = editable(planId, userId);
        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("VALIDATION_ERROR", "Укажите название");
            }
            p.setTitle(request.title().trim());
        }
        if (request.amount() != null) p.setAmount(request.amount());
        if (request.categoryId() != null) {
            requireCategory(request.categoryId(), p.getType());
            p.setCategoryId(request.categoryId());
        }
        if (request.repeat() != null) p.setRepeat(request.repeat());
        if (request.date() != null) setDate(p, request.date());
        if (request.active() != null) p.setActive(request.active());
        return PlanResponse.of(p);
    }

    @Override
    public PlanCompletion complete(UUID planId, UUID userId, CompletePlanRequest request) {
        PlannedTransaction p = editable(planId, userId);
        // Создание операции проверит права, категорию, доходы группы и что дата не в будущем
        TransactionResponse tx = transactionService.create(p.getGroupId(), userId, new CreateTransactionRequest(
                p.getType(),
                request != null && request.amount() != null ? request.amount() : p.getAmount(),
                p.getCategoryId(),
                p.getTitle(),
                request == null ? null : request.date()));
        log.info("План {} выполнен: операция {}", planId, tx.id());
        return new PlanCompletion(tx, advance(p));
    }

    @Override
    public PlanResponse skip(UUID planId, UUID userId) {
        PlannedTransaction p = editable(planId, userId);
        log.info("План {}: платёж {} пропущен", planId, p.getNextDate());
        return advance(p);
    }

    @Override
    public void delete(UUID planId, UUID userId) {
        PlannedTransaction p = editable(planId, userId);
        planRepository.delete(p);
    }

    // ------------------------------------------------------------ helpers

    /** Сдвиг на следующий период; разовый план после выполнения не нужен. */
    private PlanResponse advance(PlannedTransaction p) {
        LocalDate next = p.dateAfter(p.getNextDate());
        if (next == null) {
            planRepository.delete(p);
            return null;
        }
        p.setNextDate(next);
        return PlanResponse.of(p);
    }

    private PlannedTransaction editable(UUID planId, UUID userId) {
        PlannedTransaction p = planRepository.findById(planId)
                .orElseThrow(() -> ApiException.notFound("PLAN_NOT_FOUND", "План не найден"));
        groupClient.requireRole(p.getGroupId(), userId, GroupRole.LEADER, GroupRole.PARENT);
        groupClient.requireWritable(p.getGroupId());
        return p;
    }

    private void requireCategory(String categoryId, TransactionType type) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> ApiException.badRequest("CATEGORY_NOT_FOUND", "Неизвестная категория"));
        if (category.getType() != type) {
            throw ApiException.badRequest("CATEGORY_TYPE_MISMATCH", "Категория не подходит для этого типа операции");
        }
    }

    private static void setDate(PlannedTransaction p, LocalDate date) {
        p.setNextDate(date);
        p.setAnchorDay(date.getDayOfMonth());
    }
}
