import { useState } from 'react';
import { useApp } from '../context/AppContext';
import { DonutChart, IncomeExpenseChart } from '../components/Charts';
import { Avatar, EmptyState, ProgressBar, StatCard } from '../components/ui';
import { getCategory } from '../utils/constants';
import { formatMoney } from '../utils/format';
import { expensesByAuthor, expensesByCategory, lastMonths, monthBudgetOf, monthTotals } from '../utils/stats';
import { CatIcon, Icon } from '../components/Icon';

export function AnalyticsPage() {
  const { myGroups, db, getUser } = useApp();
  const [groupId, setGroupId] = useState(myGroups[0]?.id ?? '');
  const [monthOffset, setMonthOffset] = useState(0);
  const group = myGroups.find((g) => g.id === groupId) ?? myGroups[0];

  if (!group) {
    return (
      <div className="card">
        <EmptyState icon="📊" title="Нет данных для аналитики" text="Вступите в группу или создайте свою." />
      </div>
    );
  }

  const now = new Date();
  const ref = new Date(now.getFullYear(), now.getMonth() - monthOffset, 1);
  const prev = new Date(ref.getFullYear(), ref.getMonth() - 1, 1);
  const tx = db.transactions.filter((t) => t.groupId === group.id);
  const cur = monthTotals(tx, ref);
  const before = monthTotals(tx, prev);
  const byCat = expensesByCategory(tx, ref);
  const prevByCat = expensesByCategory(tx, prev);
  const byAuthor = expensesByAuthor(tx, ref);
  const months = lastMonths(tx, 12);
  const avgExpense = months.reduce((s, m) => s + m.expense, 0) / months.filter((m) => m.expense > 0).length || 0;
  const savingsRate = cur.income > 0 ? Math.round(((cur.income - cur.expense) / cur.income) * 100) : 0;
  const diff = (a: number, b: number) => (b ? Math.round(((a - b) / b) * 100) : 0);
  const c = group.currency;

  const catRows = Object.entries(byCat).sort((a, b) => b[1] - a[1]);
  const maxCat = Math.max(1, ...catRows.map(([, v]) => v));

  const budget = monthBudgetOf(group);
  const trend = (a: number, b: number, goodWhenUp: boolean) => {
    if (!b) return undefined;
    const d = diff(a, b);
    const good = d === 0 || (d > 0) === goodWhenUp;
    return (
      <span className={`row ${good ? 'text-success' : 'text-danger'}`} style={{ gap: 4, display: 'inline-flex' }}>
        <Icon name={d >= 0 ? 'up' : 'down'} size={14} /> {Math.abs(d)}% к прошлому месяцу
      </span>
    );
  };

  return (
    <>
      <div className="page-header" style={{ alignItems: 'center' }}>
        <div>
          <h1>Аналитика</h1>
          <p>Куда уходят деньги и как меняются траты</p>
        </div>
        <div className="row wrap">
          <select className="select select-pill" value={group.id} onChange={(e) => setGroupId(e.target.value)} aria-label="Группа">
            {myGroups.map((g) => (
              <option key={g.id} value={g.id}>
                {g.name}
              </option>
            ))}
          </select>
          <div className="month-nav" style={{ gap: 6 }}>
            <button className="icon-btn" onClick={() => setMonthOffset((m) => m + 1)} disabled={monthOffset >= 11} aria-label="Предыдущий месяц">
              <Icon name="chevronLeft" />
            </button>
            <span className="bold" style={{ minWidth: 130, textAlign: 'center', textTransform: 'capitalize' }}>
              {ref.toLocaleDateString('ru-RU', { month: 'long', year: 'numeric' }).replace(' г.', '')}
            </span>
            <button className="icon-btn" onClick={() => setMonthOffset((m) => m - 1)} disabled={monthOffset === 0} aria-label="Следующий месяц">
              <Icon name="chevronRight" />
            </button>
          </div>
        </div>
      </div>

      <div className="grid grid-4">
        {group.hasIncome ? (
          <StatCard icon="📈" label="Доходы" value={formatMoney(cur.income, c)} hint={trend(cur.income, before.income, true)} />
        ) : (
          <StatCard icon="🧾" label="Потрачено всего" value={formatMoney(tx.reduce((s, t) => s + (t.type === 'expense' ? t.amount : 0), 0), c)} hint="за всё время группы" />
        )}
        <StatCard icon="📉" label={group.hasIncome ? 'Расходы' : 'Траты'} value={formatMoney(cur.expense, c)} hint={trend(cur.expense, before.expense, false)} />
        <StatCard icon="📅" label="Средние расходы" value={formatMoney(avgExpense, c)} hint="в месяц за последний год" />
        {group.hasIncome ? (
          <StatCard hero icon="🐷" label="Норма сбережений" value={`${savingsRate}%`} hint={`Отложено ${formatMoney(cur.income - cur.expense, c)}`} />
        ) : (
          <StatCard
            hero
            icon="🎯"
            label="Бюджет месяца"
            value={budget ? `${Math.round((cur.expense / budget) * 100)}%` : '—'}
            hint={budget ? `использовано из ${formatMoney(budget, c)}` : 'бюджет не задан'}
          />
        )}
      </div>

      <div className="card mt-16">
        <div className="card-header">
          <h3>Динамика за 12 месяцев</h3>
        </div>
        <IncomeExpenseChart data={months} currency={c} expensesOnly={!group.hasIncome} highlight={11 - monthOffset} />
      </div>

      <div className="grid grid-2 mt-16" style={{ alignItems: "start" }}>
        <div className="card">
          <div className="card-header">
            <h3>Расходы по категориям</h3>
          </div>
          {catRows.length === 0 ? (
            <EmptyState icon="🍃" title="В этом месяце расходов нет" />
          ) : (
            <div className="stack" style={{ gap: 12 }}>
              {catRows.map(([id, v]) => {
                const cat = getCategory(id);
                const d = diff(v, prevByCat[id] ?? 0);
                const limit = group.budgets[id];
                return (
                  <div key={id} className="row" style={{ gap: 12, alignItems: 'center' }}>
                    <CatIcon cat={cat} size={18} />
                    <div style={{ flex: 1, minWidth: 0 }}>
                    <div className="row-between small" style={{ marginBottom: 6 }}>
                      <span className="bold">{cat.name}</span>
                      <span>
                        <b>{formatMoney(v, c)}</b>
                        {limit ? <span className="muted"> из {formatMoney(limit, c)}</span> : null}
                        {prevByCat[id] ? (
                          <span className={`bold ${d > 0 ? 'text-danger' : 'text-success'}`} style={{ marginLeft: 8, display: 'inline-flex', alignItems: 'center', gap: 2 }}>
                            <Icon name={d > 0 ? 'up' : 'down'} size={13} />
                            {Math.abs(d)}%
                          </span>
                        ) : null}
                      </span>
                    </div>
                    {limit ? <ProgressBar value={v} max={limit} /> : <ProgressBar value={v} max={maxCat} color={cat.color} />}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        <div className="stack">
          <div className="card">
            <div className="card-header">
              <h3>Структура</h3>
            </div>
            {catRows.length ? <DonutChart values={byCat} currency={c} size={170} legendLimit={5} /> : <p className="muted small">Нет данных</p>}
          </div>
          {group.hasIncome && (
            <div className="card">
              <div className="card-header">
                <h3>Норма сбережений по месяцам</h3>
              </div>
              <div className="stack" style={{ gap: 10 }}>
                {months.slice(-6).map((m, i) => {
                  const rate = m.income > 0 ? Math.round(((m.income - m.expense) / m.income) * 100) : 0;
                  const isCur = i === 5 - monthOffset;
                  return (
                    <div key={m.date.toISOString()} className="row" style={{ gap: 12 }}>
                      <span className={`small ${isCur ? 'bold' : 'muted'}`} style={{ width: 36 }}>
                        {m.date.toLocaleDateString('ru-RU', { month: 'short' }).replace('.', '')}
                      </span>
                      <div className="goal-bar" style={{ flex: 1, height: 12, background: 'var(--ring-track)' }}>
                        <div style={{ width: `${Math.max(0, Math.min(100, rate))}%`, background: isCur ? 'var(--primary)' : 'var(--ring-plan)' }} />
                      </div>
                      <b className={`small ${rate < 0 ? 'text-danger' : ''}`} style={{ width: 44, textAlign: 'right' }}>
                        {m.income > 0 ? `${rate}%` : '—'}
                      </b>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
          <div className="card">
            <div className="card-header">
              <h3>Кто сколько потратил</h3>
            </div>
            {Object.keys(byAuthor).length === 0 ? (
              <p className="muted small">Нет данных</p>
            ) : (
              <div className="list">
                {Object.entries(byAuthor)
                  .sort((a, b) => b[1] - a[1])
                  .map(([uid, v]) => {
                    const u = getUser(uid);
                    return (
                      <div className="list-item" key={uid}>
                        <Avatar user={u} size={30} />
                        <div className="list-item-main">
                          {u?.firstName} {u?.lastName}
                          <div className="mt-8">
                            <ProgressBar value={v} max={cur.expense} color="var(--primary)" />
                          </div>
                        </div>
                        <b className="nowrap">{formatMoney(v, c)}</b>
                      </div>
                    );
                  })}
              </div>
            )}
          </div>
        </div>
      </div>
    </>
  );
}
