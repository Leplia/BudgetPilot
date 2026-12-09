package org.budget.transactionservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.budget.transactionservice.client.GroupClient;
import org.budget.transactionservice.client.GroupRole;
import org.budget.transactionservice.dto.response.Responses.GroupOverview;
import org.budget.transactionservice.dto.response.Responses.MonthlyStat;
import org.budget.transactionservice.dto.response.Responses.SummaryResponse;
import org.budget.transactionservice.model.TransactionType;
import org.budget.transactionservice.repository.DatedAmount;
import org.budget.transactionservice.repository.TransactionRepository;
import org.budget.transactionservice.repository.TypeSum;
import org.budget.transactionservice.service.Months;
import org.budget.transactionservice.service.StatsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsServiceImpl implements StatsService {
    static final int MAX_MONTHS = 36;

    private final TransactionRepository transactionRepository;
    private final GroupClient groupClient;
    private final Clock clock;

    @Override
    public SummaryResponse summary(UUID groupId, UUID userId, String month) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        return summaryOf(groupId, Months.parseOrCurrent(month, clock));
    }

    @Override
    public Map<String, BigDecimal> byCategory(UUID groupId, UUID userId, String month) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        YearMonth ym = Months.parseOrCurrent(month, clock);
        Map<String, BigDecimal> result = new TreeMap<>();
        transactionRepository.sumByCategoryBetween(groupId, TransactionType.EXPENSE, Months.start(ym), Months.end(ym))
                .forEach(s -> result.put(s.categoryId(), money(s.total())));
        return result;
    }

    @Override
    public List<MonthlyStat> monthly(UUID groupId, UUID userId, int months) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        int count = Math.min(Math.max(months, 1), MAX_MONTHS);
        YearMonth last = YearMonth.now(clock.withZone(ZoneOffset.UTC));
        YearMonth first = last.minusMonths(count - 1L);

        // Все месяцы периода, включая пустые, в хронологическом порядке
        Map<YearMonth, BigDecimal[]> buckets = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            buckets.put(m, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (DatedAmount a : transactionRepository.amountsBetween(groupId, Months.start(first), Months.end(last))) {
            BigDecimal[] bucket = buckets.get(Months.of(a.date()));
            if (bucket == null) continue;
            int idx = a.type() == TransactionType.INCOME ? 0 : 1;
            bucket[idx] = bucket[idx].add(a.amount());
        }
        return buckets.entrySet().stream()
                .map(e -> new MonthlyStat(e.getKey().toString(), money(e.getValue()[0]), money(e.getValue()[1])))
                .toList();
    }

    @Override
    public Map<UUID, BigDecimal> byAuthor(UUID groupId, UUID userId, String month) {
        groupClient.requireRole(groupId, userId, GroupRole.values());
        YearMonth ym = Months.parseOrCurrent(month, clock);
        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        transactionRepository.sumByAuthorBetween(groupId, TransactionType.EXPENSE, Months.start(ym), Months.end(ym))
                .stream()
                .sorted(Comparator.comparing(s -> s.total(), Comparator.reverseOrder()))
                .forEach(s -> result.put(s.authorId(), money(s.total())));
        return result;
    }

    @Override
    public List<GroupOverview> overview(UUID userId, String month) {
        YearMonth ym = Months.parseOrCurrent(month, clock);
        return groupClient.groupIdsOf(userId).stream()
                .map(groupId -> {
                    SummaryResponse s = summaryOf(groupId, ym);
                    return new GroupOverview(groupId, groupClient.currencyOf(groupId).orElse(null),
                            s.balance(), s.income(), s.expense());
                })
                .toList();
    }

    private SummaryResponse summaryOf(UUID groupId, YearMonth ym) {
        Map<TransactionType, BigDecimal> allTime = toMap(transactionRepository.sumByTypeAllTime(groupId));
        Map<TransactionType, BigDecimal> inMonth =
                toMap(transactionRepository.sumByTypeBetween(groupId, Months.start(ym), Months.end(ym)));

        BigDecimal balance = allTime.get(TransactionType.INCOME).subtract(allTime.get(TransactionType.EXPENSE));
        return new SummaryResponse(ym.toString(), money(balance),
                money(inMonth.get(TransactionType.INCOME)), money(inMonth.get(TransactionType.EXPENSE)));
    }

    private static Map<TransactionType, BigDecimal> toMap(List<TypeSum> sums) {
        Map<TransactionType, BigDecimal> map = new EnumMap<>(TransactionType.class);
        for (TransactionType type : TransactionType.values()) {
            map.put(type, BigDecimal.ZERO);
        }
        sums.forEach(s -> map.put(s.type(), s.total() == null ? BigDecimal.ZERO : s.total()));
        return map;
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
