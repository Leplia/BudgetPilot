-- Тестовые данные для разработки и демонстрации (профили local и docker)
-- Группа «Семья Лепля» (BYN): Михаил — лидер, Анна — родитель, Мария — ребёнок (лимит 50 BYN)
-- Группа «Браславские озёра» (BYN): Дмитрий Козлов — лидер, Михаил — родитель

-- Запросы на покупку от Марии
INSERT INTO purchase_requests (id, group_id, author_id, title, amount, category_id, comment, priority, status,
                               reviewed_by, review_comment, reviewed_at, created_at, created_by) VALUES
    ('7c1e2d3f-4a5b-4c6d-8e7f-9a0b1c2d3e4f', '1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', '9f8e7d6c-5b4a-4321-8fed-cba987654321',
     'Билет в кино', 15.00, 'fun', 'Новый мультфильм в «Октябре»', 'LOW', 'APPROVED',
     'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'Хорошо, только не на поздний сеанс', '2026-10-17 18:40+03', '2026-10-17 16:05+03',
     '9f8e7d6c-5b4a-4321-8fed-cba987654321'),
    ('a3f1c2d4-8b7e-4f3a-9c21-0d5e6f7a8b9c', '1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', '9f8e7d6c-5b4a-4321-8fed-cba987654321',
     'Кроссовки для физкультуры', 160.00, 'clothes', 'Старые стали малы', 'HIGH', 'PENDING',
     NULL, NULL, NULL, '2026-11-24 19:12+03', '9f8e7d6c-5b4a-4321-8fed-cba987654321');

-- Операции семьи Лепля (сентябрь — ноябрь 2026)
INSERT INTO transactions (group_id, type, amount, category_id, description, author_id, operation_date, request_id, created_by) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  2400.00, 'salary',    'Зарплата Михаила',     'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-09-05 10:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  1800.00, 'salary',    'Зарплата Анны',        'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-09-06 10:00+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  420.00, 'home',      'Коммунальные услуги',  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-09-10 19:30+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  186.40, 'food',      'Продукты на неделю',   'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-09-13 12:15+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',   64.00, 'transport', 'Проездной',            'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-09-15 08:20+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  210.75, 'food',      'Закупка в гипермаркете','a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-09-27 17:45+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  2400.00, 'salary',    'Зарплата Михаила',     'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-10-05 10:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  1800.00, 'salary',    'Зарплата Анны',        'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-10-06 10:00+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  435.20, 'home',      'Коммунальные услуги',  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-10-10 19:10+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',   92.30, 'health',    'Аптека',               'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-10-12 11:00+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  243.10, 'food',      'Продукты',             'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-10-14 18:30+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',   15.00, 'fun',       'Билет в кино',         'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-10-17 18:40+03', '7c1e2d3f-4a5b-4c6d-8e7f-9a0b1c2d3e4f', 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',   48.60, 'cafe',      'Семейный ужин',        'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-10-19 20:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  120.00, 'education', 'Кружок робототехники', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-10-25 09:30+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  2400.00, 'salary',    'Зарплата Михаила',     'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-11-05 10:00+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'INCOME',  1800.00, 'salary',    'Зарплата Анны',        'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-11-06 10:00+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  448.90, 'home',      'Коммунальные услуги',  'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-11-10 19:05+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',  198.55, 'food',      'Продукты на неделю',   'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-11-15 12:40+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'EXPENSE',   35.80, 'cafe',      'Кофе и десерты',       'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', '2026-11-22 16:20+03', NULL, 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02'),
-- «Браславские озёра»
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'EXPENSE',  180.00, 'travel',    'Аренда домика',        'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03', '2026-09-20 12:00+03', NULL, 'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03'),
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'EXPENSE',   72.40, 'food',      'Продукты в дорогу',    'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', '2026-09-20 09:10+03', NULL, 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01');
