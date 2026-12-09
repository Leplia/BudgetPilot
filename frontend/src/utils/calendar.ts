import type { Plan } from '../types';

/** Даты в календаре — строки YYYY-MM-DD в местном времени. */

function pad(n: number): string {
  return String(n).padStart(2, '0');
}

export function isoDate(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function todayIso(): string {
  return isoDate(new Date());
}

/** Строка YYYY-MM-DD → Date в полночь местного времени */
export function parseIso(iso: string): Date {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return new Date(y, m - 1, d);
}

/** Местная дата операции (operation_date приходит в UTC) */
export function localDayOf(isoDateTime: string): string {
  return isoDate(new Date(isoDateTime));
}

export function addDays(iso: string, days: number): string {
  const d = parseIso(iso);
  d.setDate(d.getDate() + days);
  return isoDate(d);
}

/** Следующая дата плана после date; null — разовый план */
export function nextPlanDate(plan: Pick<Plan, 'repeat' | 'anchorDay'>, date: string): string | null {
  if (plan.repeat === 'none') return null;
  if (plan.repeat === 'weekly') return addDays(date, 7);
  const d = parseIso(date);
  const first = new Date(d.getFullYear(), d.getMonth() + 1, 1);
  const last = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
  first.setDate(Math.min(plan.anchorDay, last));
  return isoDate(first);
}

/** Даты платежей плана в диапазоне [from, to] (включительно), начиная с ближайшей */
export function planOccurrences(plan: Plan, from: string, to: string, limit = 400): string[] {
  if (!plan.active) return [];
  const result: string[] = [];
  let date: string | null = plan.nextDate;
  for (let i = 0; date && date <= to && i < limit; i++) {
    if (date >= from) result.push(date);
    date = nextPlanDate(plan, date);
  }
  return result;
}

export interface CalendarDay {
  date: string;
  day: number;
  inMonth: boolean;
}

/** Матрица месяца: строки — недели (с понедельника), колонки — дни */
export function monthMatrix(year: number, month: number): CalendarDay[][] {
  const first = new Date(year, month, 1);
  const shift = (first.getDay() + 6) % 7; // понедельник = 0
  const start = new Date(year, month, 1 - shift);
  const last = new Date(year, month + 1, 0);
  const weeks: CalendarDay[][] = [];
  const cursor = new Date(start);
  while (cursor <= last || weeks.length === 0 || weeks[weeks.length - 1].length < 7) {
    if (weeks.length === 0 || weeks[weeks.length - 1].length === 7) {
      if (cursor > last) break;
      weeks.push([]);
    }
    weeks[weeks.length - 1].push({ date: isoDate(cursor), day: cursor.getDate(), inMonth: cursor.getMonth() === month });
    cursor.setDate(cursor.getDate() + 1);
  }
  return weeks;
}

export const WEEKDAYS = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];

export const REPEAT_LABELS: Record<Plan['repeat'], string> = {
  none: 'Разово',
  weekly: 'Каждую неделю',
  monthly: 'Каждый месяц',
};

export function monthTitle(year: number, month: number): string {
  const s = new Date(year, month, 1).toLocaleDateString('ru-RU', { month: 'long', year: 'numeric' });
  return s.charAt(0).toUpperCase() + s.slice(1).replace(' г.', '');
}

export function formatDay(iso: string): string {
  const d = parseIso(iso);
  return d.toLocaleDateString('ru-RU', {
    day: 'numeric',
    month: 'long',
    year: d.getFullYear() !== new Date().getFullYear() ? 'numeric' : undefined,
  });
}
