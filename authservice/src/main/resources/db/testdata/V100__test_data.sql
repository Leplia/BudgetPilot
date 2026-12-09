-- Тестовые данные для разработки и демонстрации (профили local и docker). Пароль у всех: demo1234
-- id учётных записей совпадают с участниками групп в groupservice
INSERT INTO users (id, first_name, last_name, country, base_currency, avatar_color, created_at) VALUES
    ('b0000000-0000-4000-8000-000000000000', 'Администратор', 'Копилки', 'BY', 'BYN', '#334155', '2026-09-01 09:00'),
    ('b0000000-0000-4000-8000-000000000001', 'Михаил', 'Лепля',  'BY', 'BYN', '#4f46e5', '2026-09-01 10:00'),
    ('b0000000-0000-4000-8000-000000000002', 'Анна',   'Лепля',  'BY', 'BYN', '#db2777', '2026-09-01 10:05'),
    ('b0000000-0000-4000-8000-000000000003', 'Мария',  'Лепля',  'BY', 'BYN', '#16a34a', '2026-09-01 10:10'),
    ('b0000000-0000-4000-8000-000000000004', 'Дмитрий','Козлов', 'BY', 'BYN', '#ea580c', '2026-09-03 18:00');

INSERT INTO credentials (id, login, email, password, user_id, email_verified, role) VALUES
    ('a1b2c3d4-0000-4e5f-8a9b-0c1d2e3f4a00', 'admin',   'admin@kopilka.by',   '$2a$10$mx.OY/hrh.SVOqhNtT8.vOrjY0aGjhGPLNqfJ7nY8/PHPvP0mJBLi', 'b0000000-0000-4000-8000-000000000000', TRUE, 'ADMIN'),
    ('a1b2c3d4-0001-4e5f-8a9b-0c1d2e3f4a01', 'mikhail', 'mikhail@kopilka.by', '$2a$10$mx.OY/hrh.SVOqhNtT8.vOrjY0aGjhGPLNqfJ7nY8/PHPvP0mJBLi', 'b0000000-0000-4000-8000-000000000001', TRUE, 'USER'),
    ('a1b2c3d4-0002-4e5f-8a9b-0c1d2e3f4a02', 'anna',    'anna@kopilka.by',    '$2a$10$mx.OY/hrh.SVOqhNtT8.vOrjY0aGjhGPLNqfJ7nY8/PHPvP0mJBLi', 'b0000000-0000-4000-8000-000000000002', TRUE, 'USER'),
    ('9f8e7d6c-5b4a-4321-8fed-cba987654321', 'maria',   'maria@kopilka.by',   '$2a$10$mx.OY/hrh.SVOqhNtT8.vOrjY0aGjhGPLNqfJ7nY8/PHPvP0mJBLi', 'b0000000-0000-4000-8000-000000000003', TRUE, 'USER'),
    ('a1b2c3d4-0003-4e5f-8a9b-0c1d2e3f4a03', 'dmitry',  'dmitry@kopilka.by',  '$2a$10$mx.OY/hrh.SVOqhNtT8.vOrjY0aGjhGPLNqfJ7nY8/PHPvP0mJBLi', 'b0000000-0000-4000-8000-000000000004', TRUE, 'USER');
