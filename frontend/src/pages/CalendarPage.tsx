import { useMemo, useState } from 'react';
import { useApp } from '../context/AppContext';
import { useRates } from '../context/RatesContext';
import { PlanModal } from '../components/modals';
import { PlanList } from '../components/PlanList';
import { TransactionList } from '../components/TransactionList';
import { EmptyState, StatCard } from '../components/ui';
import { Icon } from '../components/Icon';
import { WEEKDAYS, formatDay, localDayOf, monthMatrix, monthTitle, planOccurrences, todayIso } from '../utils/calendar';
import { formatMoney } from '../utils/format';
import { getRole, permissions } from '../utils/permissions';
import type { Plan, Transaction } from '../types';

interface DayData {
  income: number;
  expense: number;
  transactions: Transaction[];
  plans: Plan[];
}

/** Календарь месяца: строки — недели, колонки — дни; в каждом дне доходы, расходы и планы. */
export function CalendarPage() {
  const { db, currentUser } = useApp();
  const { convert } = useRates();
  const now = new Date();
  const [cursor, setCursor] = useState({ year: now.getFullYear(), month: now.getMonth() });
  const [groupId, setGroupId] = useState('');
  const [selected, setSelected] = useState<string>(todayIso());
  const [planOpen, setPlanOpen] = useState(false);
  const [show, setShow] = useState({ income: true, expense: true, plans: true });
  const today = todayIso();

  const base = currentUser?.baseCurrency ?? 'RUB';
  const group = db.groups.find((g) => g.id === groupId);
  // По одной группе — в её валюте, по всем — в основной валюте пользователя
  const currency = group?.currency ?? base;
  const currencyOfGroup = (id: string) => db.groups.find((g) => g.id === id)?.currency ?? base;
  const amountIn = (amount: number, gid: string) => (group ? amount : convert(amount, currencyOfGroup(gid), base));

  const weeks = useMemo(() => monthMatrix(cursor.year, cursor.month), [cursor]);
  const from = weeks[0][0].date;
  const to = weeks[weeks.length - 1][6].date;

  const days = useMemo(() => {
    const map = new Map<string, DayData>();
    const get = (d: string) => {
      let v = map.get(d);
      if (!v) map.set(d, (v = { income: 0, expense: 0, transactions: [], plans: [] }));
      return v;
    };
    for (const t of db.transactions) {
      if (groupId && t.groupId !== groupId) continue;
      const d = localDayOf(t.date);
      if (d < from || d > to) continue;
      const v = get(d);
      v.transactions.push(t);
      if (t.type === 'income') v.income += amountIn(t.amount, t.groupId);
      else v.expense += amountIn(t.amount, t.groupId);
    }
    for (const p of db.plans) {
      if (groupId && p.groupId !== groupId) continue;
      if (db.groups.find((g) => g.id === p.groupId)?.archived) continue;
      for (const d of planOccurrences(p, from, to)) get(d).plans.push(p);
    }
    return map;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [db.transactions, db.plans, db.groups, groupId, from, to, convert]);

  // Итоги месяца: факт и то, что ещё запланировано
  const monthKey = `${cursor.year}-${String(cursor.month + 1).padStart(2, '0')}`;
  let factIncome = 0;
  let factExpense = 0;
  let planIncome = 0;
  let planExpense = 0;
  for (const [d, v] of days) {
    if (!d.startsWith(monthKey)) continue;
    factIncome += v.income;
    factExpense += v.expense;
    for (const p of v.plans) {
      const a = amountIn(p.amount, p.groupId);
      if (p.type === 'income') planIncome += a;
      else planExpense += a;
    }
  }

  const move = (delta: number) =>
    setCursor((c) => {
      const d = new Date(c.year, c.month + delta, 1);
      return { year: d.getFullYear(), month: d.getMonth() };
    });
  const goToday = () => {
    setCursor({ year: now.getFullYear(), month: now.getMonth() });
    setSelected(today);
  };

  const selectedDay = days.get(selected);
  const planGroups = db.groups.filter((g) => {
    const r = getRole(g, currentUser?.id);
    return r && permissions.managePlans(r) && !g.archived;
  });
  const anyIncome = group ? group.hasIncome : db.groups.some((g) => g.hasIncome);

  const forecast = factIncome + planIncome - factExpense - planExpense;

  return (
    <>
      <div className="page-header" style={{ alignItems: 'center' }}>
        <div className="month-nav">
          <button className="icon-btn" onClick={() => move(-1)} aria-label="Предыдущий месяц">
            <Icon name="chevronLeft" />
          </button>
          <h1>{monthTitle(cursor.year, cursor.month)}</h1>
          <button className="icon-btn" onClick={() => move(1)} aria-label="Следующий месяц">
            <Icon name="chevronRight" />
          </button>
          <button className="btn btn-secondary btn-sm" onClick={goToday}>
            Сегодня
          </button>
        </div>
        <div className="row wrap">
          <select className="select select-pill" value={groupId} onChange={(e) => setGroupId(e.target.value)} aria-label="Группа">
            <option value="">Все группы</option>
            {db.groups.map((g) => (
              <option key={g.id} value={g.id}>
                {g.name}
              </option>
            ))}
          </select>
          {planGroups.length > 0 && (
            <button className="btn" onClick={() => setPlanOpen(true)}>
              <Icon name="plus" size={18} /> План
            </button>
          )}
        </div>
      </div>

      <div className="grid grid-4">
        {anyIncome && (
          <StatCard icon="📈" label="Доходы за месяц" value={<span className="text-success">{formatMoney(factIncome, currency)}</span>} hint={planIncome ? `ещё по плану ${formatMoney(planIncome, currency)}` : undefined} />
        )}
        <StatCard icon="📉" label="Расходы за месяц" value={formatMoney(factExpense, currency)} hint={planExpense ? `ещё по плану ${formatMoney(planExpense, currency)}` : undefined} />
        <StatCard icon="📅" label="Запланировано трат" value={formatMoney(planExpense, currency)} hint="по активным планам этого месяца" />
        {anyIncome ? (
          <StatCard
            hero
            icon="🧮"
            label="Прогноз на конец месяца"
            value={formatMoney(forecast, currency, { sign: true })}
            hint="доходы минус расходы с учётом планов"
          />
        ) : (
          <StatCard hero icon="🧾" label="Всего за месяц" value={formatMoney(factExpense + planExpense, currency)} hint="факт и планы вместе" />
        )}
      </div>

      <div className="cal-layout mt-16">
        <div className="card">
          <div className="row wrap small" style={{ marginBottom: 14, gap: 18 }}>
            {anyIncome && (
              <label className="legend-toggle">
                <input type="checkbox" checked={show.income} onChange={(e) => setShow((s) => ({ ...s, income: e.target.checked }))} />
                <i className="legend-dot legend-income" /> Доходы
              </label>
            )}
            <label className="legend-toggle">
              <input type="checkbox" checked={show.expense} onChange={(e) => setShow((s) => ({ ...s, expense: e.target.checked }))} />
              <i className="legend-dot" style={{ background: 'var(--primary-soft)', boxShadow: 'inset 0 0 0 2px var(--ring-plan)' }} /> Расходы
            </label>
            <label className="legend-toggle">
              <input type="checkbox" checked={show.plans} onChange={(e) => setShow((s) => ({ ...s, plans: e.target.checked }))} />
              <i className="legend-dot" style={{ border: '2px dashed var(--dash)' }} /> Планы
            </label>
            <span className="legend-toggle" style={{ cursor: 'default' }}>
              <i className="legend-dot" style={{ background: 'var(--danger)' }} /> Просрочено
            </span>
          </div>

          <div className="calendar">
            {WEEKDAYS.map((w, i) => (
              <div key={w} className={`calendar-head ${i >= 5 ? 'weekend' : ''}`}>
                {w}
              </div>
            ))}
            {weeks.flat().map((d) => {
              const v = days.get(d.date);
              const plans = show.plans ? v?.plans ?? [] : [];
              return (
                <button
                  key={d.date}
                  className={[
                    'calendar-day',
                    d.inMonth ? '' : 'other-month',
                    d.date === today ? 'today' : '',
                    d.date === selected ? 'selected' : '',
                  ].join(' ')}
                  onClick={() => setSelected(d.date)}
                >
                  <span className="calendar-date">{d.day}</span>
                  {show.income && v && v.income > 0 && <span className="cal-chip cal-income">+{formatMoney(v.income, currency)}</span>}
                  {show.expense && v && v.expense > 0 && <span className="cal-chip cal-expense">−{formatMoney(v.expense, currency)}</span>}
                  {plans.slice(0, 2).map((p) => (
                    <span
                      key={p.id}
                      className={`cal-chip cal-plan ${d.date < today ? 'overdue' : ''}`}
                      title={`${p.title}: ${formatMoney(p.amount, currencyOfGroup(p.groupId))}`}
                    >
                      {p.title}
                    </span>
                  ))}
                  {plans.length > 2 && <span className="cal-more">ещё {plans.length - 2}</span>}
                </button>
              );
            })}
          </div>
        </div>

        <div className="card stack" style={{ gap: 14 }}>
          <div>
            <div className="day-label" style={{ paddingTop: 0 }}>
              {selected === today ? 'Сегодня' : selected < today ? 'Прошедший день' : 'Впереди'}
            </div>
            <h2 style={{ textTransform: 'none' }}>{formatDay(selected)}</h2>
          </div>
          {!selectedDay || (selectedDay.transactions.length === 0 && selectedDay.plans.length === 0) ? (
            <EmptyState icon="🗓️" title="В этот день ничего нет" text="Здесь появятся операции и запланированные платежи." />
          ) : (
            <>
              {(selectedDay.income > 0 || selectedDay.expense > 0) && (
                <div className="row" style={{ gap: 10 }}>
                  {selectedDay.income > 0 && (
                    <div className="tile tile-success" style={{ flex: 1 }}>
                      <span className="small muted">Доходы</span>
                      <div className="bold text-success">{formatMoney(selectedDay.income, currency, { sign: true })}</div>
                    </div>
                  )}
                  {selectedDay.expense > 0 && (
                    <div className="tile tile-accent" style={{ flex: 1 }}>
                      <span className="small muted">Расходы</span>
                      <div className="bold">{formatMoney(-selectedDay.expense, currency)}</div>
                    </div>
                  )}
                </div>
              )}
              {selectedDay.plans.length > 0 && (
                <div>
                  <h4 style={{ marginBottom: 8 }}>По плану</h4>
                  <PlanList plans={selectedDay.plans} showGroup={!groupId} date={selected} />
                </div>
              )}
              {selectedDay.transactions.length > 0 && (
                <div>
                  <h4 style={{ marginBottom: 8 }}>Операции</h4>
                  <TransactionList
                    transactions={[...selectedDay.transactions].sort((a, b) => b.date.localeCompare(a.date))}
                    currencyOf={(t) => currencyOfGroup(t.groupId)}
                    showGroup={!groupId}
                  />
                </div>
              )}
            </>
          )}
          {planGroups.length > 0 && (
            <button className="btn btn-dashed" onClick={() => setPlanOpen(true)}>
              <Icon name="plus" size={18} /> План на этот день
            </button>
          )}
        </div>
      </div>

      {planOpen && (
        <PlanModal
          groups={planGroups}
          defaultGroupId={group && planGroups.some((g) => g.id === group.id) ? group.id : undefined}
          defaultDate={selected >= today ? selected : today}
          onClose={() => setPlanOpen(false)}
        />
      )}
    </>
  );
}
