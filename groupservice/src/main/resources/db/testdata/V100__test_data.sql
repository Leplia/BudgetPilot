-- Тестовые данные для разработки и демонстрации (профили local и docker)
-- Пользователи — учётные записи authservice (V100 там): Михаил, Анна, Мария Лепля, Дмитрий Козлов
INSERT INTO family_groups (id, name, description, icon, currency, owner_id, invite_code, created_at, created_by) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'Семья Лепля', 'Общий бюджет семьи', '🏠', 'BYN',
     'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'KPL7X2QM', '2026-09-01 10:15', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01'),
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'Браславские озёра', 'Поездка на выходные', '⛺', 'BYN',
     'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03', 'BRSL4N8T', '2026-09-03 18:10', 'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03');

INSERT INTO group_members (group_id, user_id, role, status, monthly_limit, created_at) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'LEADER', 'ACTIVE', NULL,  '2026-09-01 10:15'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'PARENT', 'ACTIVE', NULL,  '2026-09-01 10:20'),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', '9f8e7d6c-5b4a-4321-8fed-cba987654321', 'CHILD',  'ACTIVE', 50.00, '2026-09-01 10:25'),
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03', 'LEADER', 'ACTIVE', NULL,  '2026-09-03 18:10'),
    ('2e3d4c5b-6f70-4b8c-9dae-1f2a3b4c5d6e', 'a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'PARENT', 'ACTIVE', NULL,  '2026-09-03 18:30');

INSERT INTO group_budgets (group_id, category_id, monthly_limit) VALUES
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'food', 700.00),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'cafe', 80.00),
    ('1d2c3b4a-5e6f-4a7b-8c9d-0e1f2a3b4c5d', 'fun',  120.00);
