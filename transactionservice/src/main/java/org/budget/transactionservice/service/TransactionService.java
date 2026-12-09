package org.budget.transactionservice.service;

import org.budget.transactionservice.dto.request.Requests.CreateTransactionRequest;
import org.budget.transactionservice.dto.response.Responses.CategoryResponse;
import org.budget.transactionservice.dto.response.Responses.PageResponse;
import org.budget.transactionservice.dto.response.Responses.TransactionResponse;
import org.budget.transactionservice.model.TransactionType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TransactionService {

    List<CategoryResponse> categories();

    PageResponse<TransactionResponse> list(UUID groupId, UUID userId, Filter filter, int page, int size);

    TransactionResponse create(UUID groupId, UUID userId, CreateTransactionRequest request);

    void delete(UUID transactionId, UUID userId);

    List<TransactionResponse> recent(UUID userId, int limit);

    /** Фильтры списка операций; from и to — даты включительно (UTC). */
    record Filter(TransactionType type, String categoryId, String search, LocalDate from, LocalDate to) {
    }
}
