package org.budget.transactionservice.dto.response;

import org.budget.transactionservice.model.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ответы transactionservice. Поля совпадают с типами фронта (src/types/index.ts). */
public final class Responses {
    private Responses() {
    }

    public record CategoryResponse(String id, String name, String icon, String color, TransactionType type) {
        public static CategoryResponse of(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.getIcon(), c.getColor(), c.getType());
        }
    }

    public record TransactionResponse(
            UUID id,
            UUID groupId,
            TransactionType type,
            BigDecimal amount,
            String categoryId,
            String description,
            UUID authorId,
            Instant date,
            UUID requestId,
            Instant createdAt
    ) {
        public static TransactionResponse of(Transaction t) {
            return new TransactionResponse(t.getId(), t.getGroupId(), t.getType(), t.getAmount(), t.getCategoryId(),
                    t.getDescription(), t.getAuthorId(), t.getDate(), t.getRequestId(), t.getCreatedAt());
        }
    }

    public record PlanResponse(
            UUID id,
            UUID groupId,
            String title,
            TransactionType type,
            BigDecimal amount,
            String categoryId,
            LocalDate nextDate,
            PlanRepeat repeat,
            /** День месяца для ежемесячного плана (31 в коротком месяце — последний день) */
            int anchorDay,
            boolean active,
            UUID authorId,
            Instant createdAt
    ) {
        public static PlanResponse of(PlannedTransaction p) {
            return new PlanResponse(p.getId(), p.getGroupId(), p.getTitle(), p.getType(), p.getAmount(),
                    p.getCategoryId(), p.getNextDate(), p.getRepeat(), p.getAnchorDay(), p.isActive(), p.getAuthorId(),
                    p.getCreatedAt());
        }
    }

    /** Итог «Выполнено»: созданная операция и план после сдвига (null — разовый план закрыт). */
    public record PlanCompletion(TransactionResponse transaction, PlanResponse plan) {
    }

    public record PurchaseRequestResponse(
            UUID id,
            UUID groupId,
            UUID authorId,
            String title,
            BigDecimal amount,
            String categoryId,
            String comment,
            String link,
            RequestPriority priority,
            RequestStatus status,
            Instant createdAt,
            UUID reviewedBy,
            String reviewComment,
            Instant reviewedAt
    ) {
        public static PurchaseRequestResponse of(PurchaseRequest r) {
            return new PurchaseRequestResponse(r.getId(), r.getGroupId(), r.getAuthorId(), r.getTitle(), r.getAmount(),
                    r.getCategoryId(), r.getComment(), r.getLink(), r.getPriority(), r.getStatus(), r.getCreatedAt(),
                    r.getReviewedBy(), r.getReviewComment(), r.getReviewedAt());
        }
    }

    /** Страница списка: page начинается с 1. */
    public record PageResponse<T>(List<T> items, long total, int page, int size) {
    }

    /** balance — за всё время, income и expense — за месяц month. */
    public record SummaryResponse(String month, BigDecimal balance, BigDecimal income, BigDecimal expense) {
    }

    public record MonthlyStat(String month, BigDecimal income, BigDecimal expense) {
    }

    /** currency берётся из groupservice; null, если он не ответил. */
    public record GroupOverview(UUID groupId, String currency, BigDecimal balance, BigDecimal income, BigDecimal expense) {
    }

    public record MySpendingResponse(String month, BigDecimal spent) {
    }
}
