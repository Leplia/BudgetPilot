package org.budget.transactionservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.budget.commonaudit.audit.Auditable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Доход или расход группы. Сумма всегда в валюте группы. */
@Entity
@Table(name = "transactions")
@Getter
@Setter
@NoArgsConstructor
public class Transaction extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "category_id", nullable = false)
    private String categoryId;

    private String description;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "operation_date", nullable = false)
    private Instant date;

    /** Запрос на покупку, из которого создан этот расход */
    @Column(name = "request_id")
    private UUID requestId;
}
