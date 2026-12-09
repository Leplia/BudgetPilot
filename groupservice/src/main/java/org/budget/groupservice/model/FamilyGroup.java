package org.budget.groupservice.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.budget.commonaudit.audit.Auditable;

import java.math.BigDecimal;
import java.util.*;

@Entity
@Table(name="family_groups")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class FamilyGroup extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;

    private String description;

    private String icon;

    /** Валюта группы, ISO 4217 */
    private String currency;

    /** Текущий лидер группы */
    @Column(name = "owner_id")
    private UUID ownerId;

    /** Код для вступления в группу; при перегенерации старый перестаёт работать */
    @Column(name = "invite_code", unique = true)
    private String inviteCode;

    @OneToMany(mappedBy = "familyGroup", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<GroupMember> members = new HashSet<>();

    @OneToMany(mappedBy = "familyGroup", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Invitation> invitations;

    /** Личный счёт или общая группа */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GroupType type = GroupType.SHARED;

    /** false — группа только тратит (поездка, ремонт): доходы не записываются, вместо баланса показываются траты */
    @Column(name = "has_income", nullable = false)
    private boolean hasIncome = true;

    /** Общий бюджет на месяц; null — считается как сумма лимитов по категориям */
    @Column(name = "monthly_budget")
    private BigDecimal monthlyBudget;

    /** Группа в архиве: только просмотр, не занимает место в лимите групп */
    @Column(nullable = false)
    private boolean archived;

    @OneToMany(mappedBy = "familyGroup", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<GroupGoal> goals = new ArrayList<>();

    /** Месячные лимиты по категориям: categoryId -> сумма */
    @ElementCollection
    @CollectionTable(name = "group_budgets", joinColumns = @JoinColumn(name = "group_id"))
    @MapKeyColumn(name = "category_id")
    @Column(name = "monthly_limit", nullable = false)
    private Map<String, BigDecimal> budgets = new HashMap<>();
}
