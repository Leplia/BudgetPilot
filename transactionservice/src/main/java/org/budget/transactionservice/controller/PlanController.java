package org.budget.transactionservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.dto.request.Requests.CompletePlanRequest;
import org.budget.transactionservice.dto.request.Requests.CreatePlanRequest;
import org.budget.transactionservice.dto.request.Requests.UpdatePlanRequest;
import org.budget.transactionservice.dto.response.Responses.PlanCompletion;
import org.budget.transactionservice.dto.response.Responses.PlanResponse;
import org.budget.transactionservice.service.PlanService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Запланированные доходы и расходы. Пользователь берётся из заголовка X-User-Id, который ставит gateway. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class PlanController {
    private static final String USER_HEADER = "X-User-Id";

    private final PlanService planService;

    @GetMapping("/groups/{groupId}/plans")
    public List<PlanResponse> listForGroup(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return planService.listForGroup(groupId, userId);
    }

    /** Планы всех моих групп (календарь, главная). */
    @GetMapping("/plans")
    public List<PlanResponse> listMine(@RequestHeader(USER_HEADER) UUID userId) {
        return planService.listMine(userId);
    }

    @PostMapping("/groups/{groupId}/plans")
    public ResponseEntity<PlanResponse> create(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                               @Valid @RequestBody CreatePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.create(groupId, userId, request));
    }

    @PatchMapping("/plans/{id}")
    public PlanResponse update(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id,
                               @Valid @RequestBody UpdatePlanRequest request) {
        return planService.update(id, userId, request);
    }

    @PostMapping("/plans/{id}/complete")
    public ResponseEntity<PlanCompletion> complete(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id,
                                                   @Valid @RequestBody(required = false) CompletePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.complete(id, userId, request));
    }

    @PostMapping("/plans/{id}/skip")
    public ResponseEntity<PlanResponse> skip(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id) {
        PlanResponse plan = planService.skip(id, userId);
        return plan == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(plan);
    }

    @DeleteMapping("/plans/{id}")
    public ResponseEntity<Void> delete(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID id) {
        planService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }
}
