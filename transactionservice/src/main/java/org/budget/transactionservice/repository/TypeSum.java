package org.budget.transactionservice.repository;

import org.budget.transactionservice.model.TransactionType;

import java.math.BigDecimal;

/** Проекция: сумма операций одного типа. */
public record TypeSum(TransactionType type, BigDecimal total) {
}
