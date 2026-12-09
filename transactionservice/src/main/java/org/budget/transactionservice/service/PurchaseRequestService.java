package org.budget.transactionservice.service;

import org.budget.transactionservice.dto.request.Requests.CreatePurchaseRequest;
import org.budget.transactionservice.dto.response.Responses.MySpendingResponse;
import org.budget.transactionservice.dto.response.Responses.PurchaseRequestResponse;
import org.budget.transactionservice.model.RequestStatus;

import java.util.List;
import java.util.UUID;

public interface PurchaseRequestService {

    /** Запросы по всем моим группам (или по одной, если указан groupId). Ребёнок видит только свои. */
    List<PurchaseRequestResponse> listMine(UUID userId, RequestStatus status, UUID groupId);

    List<PurchaseRequestResponse> listForGroup(UUID groupId, UUID userId, RequestStatus status);

    PurchaseRequestResponse create(UUID groupId, UUID userId, CreatePurchaseRequest request);

    /** В одной транзакции: статус approved + расход с requestId. Только из pending. */
    PurchaseRequestResponse approve(UUID requestId, UUID reviewerId, String comment);

    PurchaseRequestResponse reject(UUID requestId, UUID reviewerId, String comment);

    /** Автор отменяет свой запрос, пока он на рассмотрении. */
    void cancel(UUID requestId, UUID userId);

    /** Сумма одобренных запросов ребёнка за месяц (блок «Мой лимит на месяц»). */
    MySpendingResponse mySpending(UUID groupId, UUID userId, String month);
}
