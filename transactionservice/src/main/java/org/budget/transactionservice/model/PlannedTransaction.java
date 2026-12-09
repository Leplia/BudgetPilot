package org.budget.transactionservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.budget.commonaudit.audit.Auditable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Запланированный доход или расход: коммуналка 10-го числа, зарплата 5-го, подарок к дню рождения. */
@Entity
@Table(name = "planned_transactions")
@Getter
@Setter
@NoArgsConstructor
public class PlannedTransaction extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "category_id", nullable = false)
    private String categoryId;

    @Column(name = "next_date", nullable = false)
    private LocalDate nextDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlanRepeat repeat;

    @Column(name = "anchor_day", nullable = false)
    private int anchorDay;

    @Column(nullable = false)
    private boolean active = true;

    /** Дата платежа после текущего; null — разовый план, следующего нет. */
    public LocalDate dateAfter(LocalDate date) {
        return switch (repeat) {
            case NONE -> null;
            case WEEKLY -> date.plusWeeks(1);
            case MONTHLY -> {
                LocalDate month = date.withDayOfMonth(1).plusMonths(1);
                yield month.withDayOfMonth(Math.min(anchorDay, month.lengthOfMonth()));
            }
        };
    }
}
