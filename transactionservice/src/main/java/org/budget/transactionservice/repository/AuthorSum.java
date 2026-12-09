package org.budget.transactionservice.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Проекция: сумма расходов одного автора. */
public record AuthorSum(UUID authorId, BigDecimal total) {
}
