package org.budget.transactionservice.repository;

import java.math.BigDecimal;

/** Проекция: сумма расходов по категории. */
public record CategorySum(String categoryId, BigDecimal total) {
}
