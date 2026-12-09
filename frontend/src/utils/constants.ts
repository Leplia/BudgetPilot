import type { Category, Role } from '../types';

export const MAX_GROUPS = 5;

export const ROLE_LABELS: Record<Role, string> = {
  leader: 'Лидер',
  parent: 'Родитель',
  child: 'Ребёнок',
};

export const ROLE_DESCRIPTIONS: Record<Role, string> = {
  leader: 'Создатель группы. Управляет участниками, бюджетом и настройками.',
  parent: 'Добавляет доходы и расходы, устанавливает лимиты, одобряет запросы.',
  child: 'Видит бюджет и может отправлять запросы на покупку.',
};

export const CATEGORIES: Category[] = [
  { id: 'salary', name: 'Зарплата', icon: '💼', color: '#4c7a34', type: 'income' },
  { id: 'freelance', name: 'Подработка', icon: '🧑‍💻', color: '#6e9b3a', type: 'income' },
  { id: 'gift-in', name: 'Подарки', icon: '🎁', color: '#8aa84f', type: 'income' },
  { id: 'other-in', name: 'Прочие доходы', icon: '💰', color: '#a3b86c', type: 'income' },
  { id: 'food', name: 'Продукты', icon: '🛒', color: '#d9774b', type: 'expense' },
  { id: 'home', name: 'Жильё и ЖКХ', icon: '🏠', color: '#4f7a8a', type: 'expense' },
  { id: 'transport', name: 'Транспорт', icon: '🚌', color: '#3f8f86', type: 'expense' },
  { id: 'health', name: 'Здоровье', icon: '💊', color: '#b8483a', type: 'expense' },
  { id: 'education', name: 'Образование', icon: '📚', color: '#8a6bb0', type: 'expense' },
  { id: 'fun', name: 'Развлечения', icon: '🎮', color: '#c2608c', type: 'expense' },
  { id: 'clothes', name: 'Одежда', icon: '👕', color: '#c49a2c', type: 'expense' },
  { id: 'cafe', name: 'Кафе', icon: '☕', color: '#8c5a3c', type: 'expense' },
  { id: 'travel', name: 'Путешествия', icon: '✈️', color: '#2f7fa8', type: 'expense' },
  { id: 'other', name: 'Прочее', icon: '📦', color: '#7c806b', type: 'expense' },
];

export const getCategory = (id: string): Category =>
  CATEGORIES.find((c) => c.id === id) ?? CATEGORIES[CATEGORIES.length - 1];

export interface Country {
  code: string;
  name: string;
  flag: string;
  currency: string;
}

export const COUNTRIES: Country[] = [
  { code: 'RU', name: 'Россия', flag: '🇷🇺', currency: 'RUB' },
  { code: 'BY', name: 'Беларусь', flag: '🇧🇾', currency: 'BYN' },
  { code: 'KZ', name: 'Казахстан', flag: '🇰🇿', currency: 'KZT' },
  { code: 'UZ', name: 'Узбекистан', flag: '🇺🇿', currency: 'UZS' },
  { code: 'AM', name: 'Армения', flag: '🇦🇲', currency: 'AMD' },
  { code: 'GE', name: 'Грузия', flag: '🇬🇪', currency: 'GEL' },
  { code: 'TR', name: 'Турция', flag: '🇹🇷', currency: 'TRY' },
  { code: 'AE', name: 'ОАЭ', flag: '🇦🇪', currency: 'AED' },
  { code: 'TH', name: 'Таиланд', flag: '🇹🇭', currency: 'THB' },
  { code: 'CN', name: 'Китай', flag: '🇨🇳', currency: 'CNY' },
  { code: 'JP', name: 'Япония', flag: '🇯🇵', currency: 'JPY' },
  { code: 'US', name: 'США', flag: '🇺🇸', currency: 'USD' },
  { code: 'GB', name: 'Великобритания', flag: '🇬🇧', currency: 'GBP' },
  { code: 'DE', name: 'Германия', flag: '🇩🇪', currency: 'EUR' },
  { code: 'FR', name: 'Франция', flag: '🇫🇷', currency: 'EUR' },
  { code: 'IT', name: 'Италия', flag: '🇮🇹', currency: 'EUR' },
  { code: 'ES', name: 'Испания', flag: '🇪🇸', currency: 'EUR' },
  { code: 'CZ', name: 'Чехия', flag: '🇨🇿', currency: 'CZK' },
  { code: 'PL', name: 'Польша', flag: '🇵🇱', currency: 'PLN' },
  { code: 'RS', name: 'Сербия', flag: '🇷🇸', currency: 'RSD' },
  { code: 'EG', name: 'Египет', flag: '🇪🇬', currency: 'EGP' },
  { code: 'VN', name: 'Вьетнам', flag: '🇻🇳', currency: 'VND' },
  { code: 'IN', name: 'Индия', flag: '🇮🇳', currency: 'INR' },
];

export const getCountry = (code: string): Country | undefined => COUNTRIES.find((c) => c.code === code);

/** Валюты, доступные для выбора (основные + валюты стран из списка) */
export const CURRENCIES: string[] = Array.from(
  new Set(['RUB', 'USD', 'EUR', 'GBP', 'CNY', 'JPY', 'CHF', ...COUNTRIES.map((c) => c.currency)]),
);

export const CURRENCY_SYMBOLS: Record<string, string> = {
  RUB: '₽', USD: '$', EUR: '€', GBP: '£', CNY: '¥', JPY: '¥', KZT: '₸', TRY: '₺',
  BYN: 'Br', UZS: 'сум', AMD: '֏', GEL: '₾', THB: '฿', AED: 'AED', INR: '₹', PLN: 'zł',
  CZK: 'Kč', CHF: 'Fr', RSD: 'дин', EGP: 'E£', VND: '₫',
};

export const GROUP_ICONS = ['👨‍👩‍👧‍👦', '🏠', '💼', '🎓', '✈️', '🐷', '🌴', '🚗', '❤️', '⭐'];

/** Цвета аватаров в палитре «Лесная поляна» (белые инициалы читаются на каждом) */
export const AVATAR_COLORS = ['#4c7a34', '#b85a30', '#2f6878', '#8a6100', '#8c4a6e', '#5b6b2e', '#3d6f63', '#9a4a3a'];
/** Прежняя палитра: такие цвета уже сохранены у пользователей и пересчитываются в новые */
export const LEGACY_AVATAR_COLORS = ['#4f46e5', '#0ea5e9', '#16a34a', '#f97316', '#ec4899', '#8b5cf6', '#14b8a6', '#ef4444'];
