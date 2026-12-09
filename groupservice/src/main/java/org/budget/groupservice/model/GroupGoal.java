package org.budget.groupservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.budget.commonaudit.audit.Auditable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Цель накоплений группы: сколько нужно собрать, сколько уже отложено и к какой дате. */
@Entity
@Table(name = "group_goals")
@NoArgsConstructor
@Getter
@Setter
public class GroupGoal extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private FamilyGroup familyGroup;

    @Column(nullable = false)
    private String title;

    private String icon;

    @Column(name = "target_amount", nullable = false)
    private BigDecimal targetAmount;

    @Column(name = "saved_amount", nullable = false)
    private BigDecimal savedAmount = BigDecimal.ZERO;

    private LocalDate deadline;
}
