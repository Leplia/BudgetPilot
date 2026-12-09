package org.budget.transactionservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.dto.request.Requests.CreatePurchaseRequest;
import org.budget.transactionservice.dto.request.Requests.ReviewRequest;
import org.budget.transactionservice.dto.response.Responses.MySpendingResponse;
import org.budget.transactionservice.dto.response.Responses.PurchaseRequestResponse;
import org.budget.transactionservice.model.RequestStatus;
import org.budget.transactionservice.service.PurchaseRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Запросы ребёнка на покупку и их рассмотрение взрослыми. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class PurchaseRequestController {
    private static final String USER_HEADER = "X-User-Id";

    private final PurchaseRequestService requestService;

    @GetMapping("/requests")
    public List<PurchaseRequestResponse> listMine(@RequestHeader(USER_HEADER) UUID userId,
                                                  @RequestParam(required = false) RequestStatus status,
                                                  @RequestParam(required = false) UUID groupId) {
        return requestService.listMine(userId, status, groupId);
    }

    @GetMapping("/groups/{groupId}/requests")
    public List<PurchaseRequestResponse> listForGroup(@RequestHeader(USER_HEADER) UUID userId,
                                                      @PathVariable UUID groupId,
                                                      @RequestParam(required = false) RequestStatus status) {
        return requestService.listForGroup(groupId, userId, status);
    }

    @PostMapping("/groups/{groupId}/requests")
    public ResponseEntity<PurchaseRequestResponse> create(@RequestHeader(USER_HEADER) UUID userId,
                                                          @PathVariable UUID groupId,
                                                          @Valid @RequestBody CreatePurchaseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.create(groupId, userId, request));
    }

    @PostMapping("/requests/{id}/approve")
    public PurchaseRequestResponse approve(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id,
                                           @Valid @RequestBody(required = false) ReviewRequest review) {
        return requestService.approve(id, userId, review == null ? null : review.comment());
    }

    @PostMapping("/requests/{id}/reject")
    public PurchaseRequestResponse reject(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id,
                                          @Valid @RequestBody(required = false) ReviewRequest review) {
        return requestService.reject(id, userId, review == null ? null : review.comment());
    }

    @DeleteMapping("/requests/{id}")
    public ResponseEntity<Void> cancel(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id) {
        requestService.cancel(id, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/groups/{groupId}/requests/my-spending")
    public MySpendingResponse mySpending(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                         @RequestParam(required = false) String month) {
        return requestService.mySpending(groupId, userId, month);
    }
}
