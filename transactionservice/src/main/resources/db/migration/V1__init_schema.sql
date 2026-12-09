-- Справочник категорий (совпадает с CATEGORIES во фронте, src/utils/constants.ts)
CREATE TABLE categories (
    id         VARCHAR(32)  PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    icon       VARCHAR(16)  NOT NULL,
    color      VARCHAR(16)  NOT NULL,
    type       VARCHAR(16)  NOT NULL,
    sort_order INT          NOT NULL
);

INSERT INTO categories (id, name, icon, color, type, sort_order) VALUES
    ('salary',    'Зарплата',      '💼', '#16a34a', 'INCOME',  1),
    ('freelance', 'Подработка',    '🧑‍💻', '#22c55e', 'INCOME',  2),
    ('gift-in',   'Подарки',       '🎁', '#4ade80', 'INCOME',  3),
    ('other-in',  'Прочие доходы', '💰', '#86efac', 'INCOME',  4),
    ('food',      'Продукты',      '🛒', '#f97316', 'EXPENSE', 5),
    ('home',      'Жильё и ЖКХ',   '🏠', '#6366f1', 'EXPENSE', 6),
    ('transport', 'Транспорт',     '🚌', '#0ea5e9', 'EXPENSE', 7),
    ('health',    'Здоровье',      '💊', '#ef4444', 'EXPENSE', 8),
    ('education', 'Образование',   '📚', '#8b5cf6', 'EXPENSE', 9),
    ('fun',       'Развлечения',   '🎮', '#ec4899', 'EXPENSE', 10),
    ('clothes',   'Одежда',        '👕', '#14b8a6', 'EXPENSE', 11),
    ('cafe',      'Кафе',          '☕', '#a16207', 'EXPENSE', 12),
    ('travel',    'Путешествия',   '✈️', '#0284c7', 'EXPENSE', 13),
    ('other',     'Прочее',        '📦', '#64748b', 'EXPENSE', 14);

-- Запросы ребёнка на покупку
CREATE TABLE purchase_requests (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id       UUID           NOT NULL,
    author_id      UUID           NOT NULL,
    title          VARCHAR(200)   NOT NULL,
    amount         DECIMAL(14, 2) NOT NULL CHECK (amount > 0),
    category_id    VARCHAR(32)    NOT NULL REFERENCES categories (id),
    comment        VARCHAR(1000),
    link           VARCHAR(1000),
    priority       VARCHAR(16)    NOT NULL,
    status         VARCHAR(16)    NOT NULL,
    reviewed_by    UUID,
    review_comment VARCHAR(1000),
    reviewed_at    TIMESTAMPTZ,

    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ,
    created_by     UUID
);

CREATE INDEX idx_purchase_requests_group_status ON purchase_requests (group_id, status);
CREATE INDEX idx_purchase_requests_author ON purchase_requests (author_id);

-- Операции: доходы и расходы группы. request_id заполнен, если расход создан одобрением запроса
CREATE TABLE transactions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id       UUID           NOT NULL,
    type           VARCHAR(16)    NOT NULL,
    amount         DECIMAL(14, 2) NOT NULL CHECK (amount > 0),
    category_id    VARCHAR(32)    NOT NULL REFERENCES categories (id),
    description    VARCHAR(500),
    author_id      UUID           NOT NULL,
    operation_date TIMESTAMPTZ    NOT NULL,
    request_id     UUID UNIQUE REFERENCES purchase_requests (id) ON DELETE SET NULL,

    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ,
    created_by     UUID
);

CREATE INDEX idx_transactions_group_date ON transactions (group_id, operation_date DESC);
CREATE INDEX idx_transactions_author ON transactions (author_id);
