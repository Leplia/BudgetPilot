-- Планы семьи и личные операции демо-пользователей (личные счета созданы в groupservice V101).
-- Ноябрьские операции семьи — в V100, здесь только недостающие
INSERT INTO planned_transactions (group_id, author_id, title, type, amount, category_id, next_date, repeat, anchor_day, created_by) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'Коммунальные услуги', 'EXPENSE', 450.00,  'home',      '2026-12-10', 'MONTHLY', 10, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'Зарплата Михаила',    'INCOME',  2400.00, 'salary',    '2026-12-05', 'MONTHLY', 5,  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'Кружок робототехники', 'EXPENSE', 120.00, 'education', '2026-11-25', 'MONTHLY', 25, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'Подарок бабушке',     'EXPENSE', 150.00,  'other',     '2026-12-14', 'NONE',    14, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'Домашний интернет',   'EXPENSE', 45.00,   'home',      '2026-12-03', 'MONTHLY', 3,  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'Продукты на неделю',  'EXPENSE', 140.00,  'food',      '2026-11-30', 'WEEKLY',  30, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('c0000000-0000-4000-8000-000000000a01', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'Абонемент в зал',     'EXPENSE', 90.00,   'health',    '2026-12-01', 'MONTHLY', 1,  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03', 'Бронь домика на май', 'EXPENSE', 320.00,  'travel',    '2027-04-15', 'NONE',    15, 'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03');

INSERT INTO transactions (group_id, type, amount, category_id, description, author_id, operation_date, request_id, created_by) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  163.80, 'food',   'Евроопт',             'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-11-16 18:30+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('c0000000-0000-4000-8000-000000000a01', 'INCOME',   350.00, 'freelance', 'Заказ на сайт',    'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-11-12 21:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('c0000000-0000-4000-8000-000000000a01', 'EXPENSE',   90.00, 'health',    'Абонемент в зал',  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-11-01 08:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('c0000000-0000-4000-8000-000000000a01', 'EXPENSE',   24.00, 'transport', 'Такси',            'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-11-19 23:10+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01');
