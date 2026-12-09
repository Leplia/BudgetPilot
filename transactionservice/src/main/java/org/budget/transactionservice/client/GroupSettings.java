package org.budget.transactionservice.client;

/** Настройки группы из groupservice (gRPC GetGroupInfo), кешируются в Redis. */
public record GroupSettings(String currency, boolean hasIncome, boolean archived, boolean personal) {
}
