package org.budget.transactionservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Справочник категорий, заполняется миграцией. Через API только читается. */
@Entity
@Table(name = "categories")
@Getter
@NoArgsConstructor
public class Category {
    @Id
    private String id;

    private String name;

    private String icon;

    private String color;

    @Enumerated(EnumType.STRING)
    private TransactionType type;

    @Column(name = "sort_order")
    private int sortOrder;
}
