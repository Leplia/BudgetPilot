-- Запланированные доходы и расходы: разовые (repeat = NONE) и регулярные (каждую неделю / каждый месяц).
-- next_date — дата ближайшего платежа; после «Выполнено» или «Пропустить» сдвигается на следующий период.
CREATE TABLE planned_transactions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id    UUID           NOT NULL,
    author_id   UUID           NOT NULL,
    title       VARCHAR(200)   NOT NULL,
    type        VARCHAR(16)    NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    amount      DECIMAL(14, 2) NOT NULL CHECK (amount > 0),
    category_id VARCHAR(32)    NOT NULL REFERENCES categories (id),
    next_date   DATE           NOT NULL,
    repeat      VARCHAR(16)    NOT NULL CHECK (repeat IN ('NONE', 'WEEKLY', 'MONTHLY')),
    -- День месяца для MONTHLY: 31 в коротком месяце превращается в последний день
    anchor_day  INT            NOT NULL CHECK (anchor_day BETWEEN 1 AND 31),
    active      BOOLEAN        NOT NULL DEFAULT TRUE,

    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ,
    created_by  UUID
);

CREATE INDEX idx_planned_transactions_group_date ON planned_transactions (group_id, next_date);
