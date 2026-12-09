package org.budget.transactionservice.service;

import org.budget.transactionservice.dto.request.Requests.CompletePlanRequest;
import org.budget.transactionservice.dto.request.Requests.CreatePlanRequest;
import org.budget.transactionservice.dto.request.Requests.UpdatePlanRequest;
import org.budget.transactionservice.dto.response.Responses.PlanCompletion;
import org.budget.transactionservice.dto.response.Responses.PlanResponse;

import java.util.List;
import java.util.UUID;

/** Планирование: будущие доходы и расходы группы (разовые и регулярные). */
public interface PlanService {

    List<PlanResponse> listForGroup(UUID groupId, UUID userId);

    /** Планы всех групп пользователя — для календаря и главной. */
    List<PlanResponse> listMine(UUID userId);

    PlanResponse create(UUID groupId, UUID userId, CreatePlanRequest request);

    PlanResponse update(UUID planId, UUID userId, UpdatePlanRequest request);

    /** Записать операцию по плану и сдвинуть его на следующий период (разовый — удалить). */
    PlanCompletion complete(UUID planId, UUID userId, CompletePlanRequest request);

    /** Пропустить ближайший платёж (разовый — удалить). null — план закрыт. */
    PlanResponse skip(UUID planId, UUID userId);

    void delete(UUID planId, UUID userId);
}
