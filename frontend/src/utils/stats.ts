import type { Group, Transaction } from '../types';
import { isSameMonth } from './format';

export function balanceOf(transactions: Transaction[]): number {
  return transactions.reduce((sum, t) => sum + (t.type === 'income' ? t.amount : -t.amount), 0);
}

export function monthTotals(transactions: Transaction[], ref: Date = new Date()) {
  let income = 0;
  let expense = 0;
  for (const t of transactions) {
    if (!isSameMonth(t.date, ref)) continue;
    if (t.type === 'income') income += t.amount;
    else expense += t.amount;
  }
  return { income, expense };
}

/** Расходы за месяц по категориям: categoryId -> сумма */
export function expensesByCategory(transactions: Transaction[], ref: Date = new Date()): Record<string, number> {
  const res: Record<string, number> = {};
  for (const t of transactions) {
    if (t.type !== 'expense' || !isSameMonth(t.date, ref)) continue;
    res[t.categoryId] = (res[t.categoryId] ?? 0) + t.amount;
  }
  return res;
}

/** Доходы и расходы за последние N месяцев (от старых к новым) */
export function lastMonths(transactions: Transaction[], n = 6) {
  const now = new Date();
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(now.getFullYear(), now.getMonth() - (n - 1 - i), 1);
    return { date: d, ...monthTotals(transactions, d) };
  });
}

/** Расходы за месяц по авторам: userId -> сумма */
export function expensesByAuthor(transactions: Transaction[], ref: Date = new Date()): Record<string, number> {
  const res: Record<string, number> = {};
  for (const t of transactions) {
    if (t.type !== 'expense' || !isSameMonth(t.date, ref)) continue;
    res[t.authorId] = (res[t.authorId] ?? 0) + t.amount;
  }
  return res;
}

/** Все траты за всё время (для групп без доходов вместо баланса) */
export function totalExpenses(transactions: Transaction[]): number {
  return transactions.reduce((sum, t) => sum + (t.type === 'expense' ? t.amount : 0), 0);
}

/** Бюджет группы на месяц: общий, если задан, иначе сумма лимитов по категориям; 0 — бюджета нет */
export function monthBudgetOf(group: Pick<Group, 'monthlyBudget' | 'budgets'>): number {
  if (group.monthlyBudget) return group.monthlyBudget;
  return Object.values(group.budgets).reduce((s, v) => s + v, 0);
}
