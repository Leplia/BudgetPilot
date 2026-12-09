/**
 * Демо-аккаунты для быстрого входа на странице логина.
 * Пользователи, группы и операции лежат в тестовых миграциях сервисов (db/testdata/V100__test_data.sql),
 * они загружаются при запуске в профилях local и docker.
 */
import type { Role } from '../types';

export const DEMO_PASSWORD = 'demo1234';

export interface DemoAccount {
  email: string;
  firstName: string;
  lastName: string;
  avatarColor: string;
  role: Role;
  note: string;
}

export const DEMO_ACCOUNTS: DemoAccount[] = [
  { email: 'mikhail@kopilka.by', firstName: 'Михаил', lastName: 'Лепля', avatarColor: '#4f46e5', role: 'leader', note: 'Лидер «Семьи Лепля», родитель в «Браславских озёрах»' },
  { email: 'anna@kopilka.by', firstName: 'Анна', lastName: 'Лепля', avatarColor: '#db2777', role: 'parent', note: 'Родитель: операции, лимиты, одобрение запросов' },
  { email: 'maria@kopilka.by', firstName: 'Мария', lastName: 'Лепля', avatarColor: '#16a34a', role: 'child', note: 'Ребёнок — может только просить (лимит 50 BYN)' },
];
