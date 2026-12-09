package org.budget.transactionservice.service;

import org.budget.transactionservice.dto.response.Responses.GroupOverview;
import org.budget.transactionservice.dto.response.Responses.MonthlyStat;
import org.budget.transactionservice.dto.response.Responses.SummaryResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Статистика считается на бэке, чтобы фронт не тянул все операции. month — строка ГГГГ-ММ или null (текущий). */
public interface StatsService {

    SummaryResponse summary(UUID groupId, UUID userId, String month);

    Map<String, BigDecimal> byCategory(UUID groupId, UUID userId, String month);

    List<MonthlyStat> monthly(UUID groupId, UUID userId, int months);

    Map<UUID, BigDecimal> byAuthor(UUID groupId, UUID userId, String month);

    List<GroupOverview> overview(UUID userId, String month);
}
