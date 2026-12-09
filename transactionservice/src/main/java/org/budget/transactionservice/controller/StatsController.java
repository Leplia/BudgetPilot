package org.budget.transactionservice.controller;

import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.dto.response.Responses.GroupOverview;
import org.budget.transactionservice.dto.response.Responses.MonthlyStat;
import org.budget.transactionservice.dto.response.Responses.SummaryResponse;
import org.budget.transactionservice.service.StatsService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Статистика. Параметр month — ГГГГ-ММ, по умолчанию текущий месяц (UTC). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class StatsController {
    private static final String USER_HEADER = "X-User-Id";

    private final StatsService statsService;

    @GetMapping("/groups/{groupId}/stats/summary")
    public SummaryResponse summary(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                   @RequestParam(required = false) String month) {
        return statsService.summary(groupId, userId, month);
    }

    @GetMapping("/groups/{groupId}/stats/by-category")
    public Map<String, BigDecimal> byCategory(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                              @RequestParam(required = false) String month) {
        return statsService.byCategory(groupId, userId, month);
    }

    @GetMapping("/groups/{groupId}/stats/monthly")
    public List<MonthlyStat> monthly(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                     @RequestParam(defaultValue = "12") int months) {
        return statsService.monthly(groupId, userId, months);
    }

    @GetMapping("/groups/{groupId}/stats/by-author")
    public Map<UUID, BigDecimal> byAuthor(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                          @RequestParam(required = false) String month) {
        return statsService.byAuthor(groupId, userId, month);
    }

    /** Сводка по всем моим группам; фронт сам переводит суммы в baseCurrency. */
    @GetMapping("/stats/overview")
    public List<GroupOverview> overview(@RequestHeader(USER_HEADER) UUID userId,
                                        @RequestParam(required = false) String month) {
        return statsService.overview(userId, month);
    }
}
