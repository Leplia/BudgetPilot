package org.budget.transactionservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.dto.request.Requests.CreateTransactionRequest;
import org.budget.transactionservice.dto.response.Responses.CategoryResponse;
import org.budget.transactionservice.dto.response.Responses.PageResponse;
import org.budget.transactionservice.dto.response.Responses.TransactionResponse;
import org.budget.transactionservice.model.TransactionType;
import org.budget.transactionservice.service.TransactionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Категории и операции. Пользователь берётся из заголовка X-User-Id, который ставит gateway. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class TransactionController {
    private static final String USER_HEADER = "X-User-Id";

    private final TransactionService transactionService;

    @GetMapping("/categories")
    public List<CategoryResponse> categories() {
        return transactionService.categories();
    }

    @GetMapping("/groups/{groupId}/transactions")
    public PageResponse<TransactionResponse> list(
            @RequestHeader(USER_HEADER) UUID userId,
            @PathVariable UUID groupId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        var filter = new TransactionService.Filter(type, categoryId, search, from, to);
        return transactionService.list(groupId, userId, filter, page, size);
    }

    @PostMapping("/groups/{groupId}/transactions")
    public ResponseEntity<TransactionResponse> create(@RequestHeader(USER_HEADER) UUID userId,
                                                      @PathVariable UUID groupId,
                                                      @Valid @RequestBody CreateTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.create(groupId, userId, request));
    }

    @DeleteMapping("/transactions/{id}")
    public ResponseEntity<Void> delete(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id) {
        transactionService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    /** Последние операции по всем моим группам (для главной). */
    @GetMapping("/transactions/recent")
    public List<TransactionResponse> recent(@RequestHeader(USER_HEADER) UUID userId,
                                            @RequestParam(defaultValue = "7") int limit) {
        return transactionService.recent(userId, limit);
    }
}
