package org.budget.transactionservice.repository;

import org.budget.transactionservice.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

/** Проекция: дата, тип и сумма операции — для помесячной статистики. */
public record DatedAmount(Instant date, TransactionType type, BigDecimal amount) {
}
