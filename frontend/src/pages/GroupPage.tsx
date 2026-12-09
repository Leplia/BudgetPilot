import { useState } from 'react';
import { Navigate, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import type { Goal, Group, Role, TransactionType } from '../types';
import { useApp } from '../context/AppContext';
import { DonutChart, IncomeExpenseChart } from '../components/Charts';
import {
  ConfirmModal,
  GoalDepositModal,
  GoalModal,
  IncomeCheckbox,
  PlanModal,
  RequestModal,
  TransactionModal,
} from '../components/modals';
import { PlanList } from '../components/PlanList';
import { RequestCard } from '../components/RequestCard';
import { Avatar, EmptyState, Field, Modal, ProgressBar, RoleBadge, Segmented, StatCard } from '../components/ui';
import { CATEGORIES, CURRENCIES, GROUP_ICONS, ROLE_LABELS, getCategory } from '../utils/constants';
import { formatDate, formatMoney, isSameMonth, pluralize } from '../utils/format';
import { getRole, permissions } from '../utils/permissions';
import { addDays, formatDay, localDayOf, todayIso } from '../utils/calendar';
import { balanceOf, expensesByCategory, lastMonths, monthBudgetOf, monthTotals, totalExpenses } from '../utils/stats';
import { CatIcon, Emo, Icon } from '../components/Icon';

type Tab = 'overview' | 'transactions' | 'plans' | 'requests' | 'members' | 'settings';

export function GroupPage() {
  const { groupId } = useParams();
  const [params, setParams] = useSearchParams();
  const { db, currentUser } = useApp();
  const group = db.groups.find((g) => g.id === groupId);
  const role = getRole(group, currentUser?.id);

  if (!group || !role) return <Navigate to="/groups" replace />;

  const tab = (params.get('tab') as Tab) ?? 'overview';
  const setTab = (t: Tab) => setParams(t === 'overview' ? {} : { tab: t });
  const pending = db.requests.filter((r) => r.groupId === group.id && r.status === 'pending').length;
  const plans = db.plans.filter((p) => p.groupId === group.id).length;
  const personal = group.type === 'personal';

  // В личном счёте нет других участников, а значит и запросов детей
  const tabs: { id: Tab; label: string; count?: number; visible: boolean }[] = [
    { id: 'overview', label: 'Обзор', visible: true },
    { id: 'transactions', label: group.hasIncome ? 'Операции' : 'Траты', visible: true },
    { id: 'plans', label: 'Планы', count: plans || undefined, visible: true },
    { id: 'requests', label: 'Запросы', count: pending || undefined, visible: !personal },
    { id: 'members', label: 'Участники', count: group.members.length, visible: !personal },
    { id: 'settings', label: 'Настройки', visible: permissions.editGroup(role) },
  ];

  const groupTx = db.transactions.filter((t) => t.groupId === group.id);
  const monthSpent = groupTx.filter((t) => t.type === 'expense' && isSameMonth(t.date)).reduce((s, t) => s + t.amount, 0);
  const memberCount = group.members.length;

  return (
    <>
      <div className="card group-head">
        <div className="group-title">
          <div className="row" style={{ gap: 16, minWidth: 0 }}>
            <div className="group-icon group-icon-lg">
              <Emo e={group.icon} size={30} />
            </div>
            <div style={{ minWidth: 0 }}>
              <div className="row wrap" style={{ gap: 8 }}>
                <h1>{group.name}</h1>
                {personal ? <span className="badge badge-info">Личный</span> : <RoleBadge role={role} />}
                {!group.hasIncome && <span className="badge badge-neutral">Только траты</span>}
                {group.archived && <span className="badge badge-warning">В архиве</span>}
              </div>
              <div className="group-meta mt-8">
                {!personal && (
                  <span>
                    {memberCount} {pluralize(memberCount, ['участник', 'участника', 'участников'])}
                  </span>
                )}
                <span>{group.currency}</span>
                {group.hasIncome ? (
                  <span>
                    баланс <b>{formatMoney(balanceOf(groupTx), group.currency)}</b>
                  </span>
                ) : (
                  <span>
                    за месяц <b>{formatMoney(monthSpent, group.currency)}</b>
                  </span>
                )}
                {group.description && <span>{group.description}</span>}
              </div>
            </div>
          </div>
          {!group.archived && <GroupActions group={group} role={role} />}
        </div>
        <div className="tabs">
          {tabs
            .filter((t) => t.visible)
            .map((t) => (
              <button key={t.id} className={`tab ${tab === t.id ? 'active' : ''}`} onClick={() => setTab(t.id)}>
                {t.label}
                {t.count !== undefined && <span className="tab-count">{t.count}</span>}
              </button>
            ))}
        </div>
      </div>

      {group.archived && (
        <div className="alert alert-warning">
          Группа в архиве: история доступна для просмотра, но новые операции, планы и запросы недоступны.
          {permissions.archiveGroup(role) && ' Вернуть её можно в настройках.'}
        </div>
      )}

      {tab === 'overview' && <OverviewTab group={group} role={role} />}
      {tab === 'transactions' && <TransactionsTab group={group} role={role} />}
      {tab === 'plans' && <PlansTab group={group} role={role} />}
      {tab === 'requests' && !personal && <RequestsTab group={group} role={role} />}
      {tab === 'members' && !personal && <MembersTab group={group} role={role} />}
      {tab === 'settings' && permissions.editGroup(role) && <SettingsTab group={group} />}
    </>
  );
}

function GroupActions({ group, role }: { group: Group; role: Role }) {
  const [modal, setModal] = useState<null | TransactionType | 'request' | 'plan'>(null);
  return (
    <div className="row wrap">
      {permissions.managePlans(role) && (
        <button className="btn btn-secondary" onClick={() => setModal('plan')}>
          <Icon name="calendar" size={16} /> Запланировать
        </button>
      )}
      {permissions.addTransactions(role) && (
        <>
          {group.hasIncome && (
            <button className="btn btn-success" onClick={() => setModal('income')}>
              <Icon name="plus" size={16} /> Доход
            </button>
          )}
          <button className="btn btn-accent" onClick={() => setModal('expense')}>
            <Icon name="minus" size={16} /> {group.hasIncome ? 'Расход' : 'Трата'}
          </button>
        </>
      )}
      {permissions.createRequests(role) && (
        <button className="btn" onClick={() => setModal('request')}>
          <Icon name="bag" size={16} /> Попросить покупку
        </button>
      )}
      {(modal === 'income' || modal === 'expense') && <TransactionModal group={group} initialType={modal} onClose={() => setModal(null)} />}
      {modal === 'request' && <RequestModal groups={[group]} onClose={() => setModal(null)} />}
      {modal === 'plan' && <PlanModal groups={[group]} onClose={() => setModal(null)} />}
    </div>
  );
}

/* ================= Обзор ================= */
function OverviewTab({ group, role }: { group: Group; role: Role }) {
  const { db, currentUser } = useApp();
  const [budgetOpen, setBudgetOpen] = useState(false);
  const tx = db.transactions.filter((t) => t.groupId === group.id);
  const { income, expense } = monthTotals(tx);
  const byCat = expensesByCategory(tx);
  const budgetEntries = Object.entries(group.budgets);
  const totalBudget = monthBudgetOf(group);
  const today = todayIso();
  const upcoming = db.plans
    .filter((p) => p.groupId === group.id && p.active)
    .sort((a, b) => a.nextDate.localeCompare(b.nextDate))
    .slice(0, 4);
  // Сколько ещё запланировано трат до конца месяца — чтобы видеть, хватит ли бюджета
  const monthEnd = (() => {
    const d = new Date();
    return new Date(d.getFullYear(), d.getMonth() + 1, 0).toISOString().slice(0, 10);
  })();
  const plannedLeft = db.plans
    .filter((p) => p.groupId === group.id && p.active && p.type === 'expense' && p.nextDate >= today && p.nextDate <= monthEnd)
    .reduce((s, p) => s + p.amount, 0);
  const canEdit = !group.archived;

  const myLimit = group.members.find((m) => m.userId === currentUser?.id)?.monthlyLimit;
  const mySpent = db.requests
    .filter((r) => r.groupId === group.id && r.authorId === currentUser?.id && r.status === 'approved' && r.reviewedAt && isSameMonth(r.reviewedAt))
    .reduce((s, r) => s + r.amount, 0);

  return (
    <div className="stack">
      {role === 'child' && myLimit !== undefined && (
        <div className="card">
          <div className="row-between">
            <h3>Мой лимит на месяц</h3>
            <span className="bold">
              {formatMoney(mySpent, group.currency)} / {formatMoney(myLimit, group.currency)}
            </span>
          </div>
          <div className="mt-8">
            <ProgressBar value={mySpent} max={myLimit} />
          </div>
          <p className="small muted mt-8">Учитываются одобренные запросы на покупку в этом месяце.</p>
        </div>
      )}

      <div className="grid grid-4">
        {group.hasIncome ? (
          <>
            <StatCard hero icon="💰" label="Баланс" value={formatMoney(balanceOf(tx), group.currency)} />
            <StatCard icon="📈" label="Доходы за месяц" value={<span className="text-success">{formatMoney(income, group.currency)}</span>} />
            <StatCard icon="📉" label="Расходы за месяц" value={formatMoney(expense, group.currency)} />
          </>
        ) : (
          <>
            {/* Группа без доходов: не баланс в минусе, а просто сумма трат */}
            <StatCard hero icon="🧾" label="Потрачено всего" value={formatMoney(totalExpenses(tx), group.currency)} />
            <StatCard icon="📉" label="Траты за месяц" value={formatMoney(expense, group.currency)} />
            <StatCard
              icon="📅"
              label="Запланировано до конца месяца"
              value={plannedLeft ? formatMoney(plannedLeft, group.currency) : '—'}
            />
          </>
        )}
        <StatCard
          icon="🎯"
          label="Бюджет на месяц"
          value={totalBudget ? formatMoney(totalBudget - expense, group.currency) : '—'}
          hint={
            totalBudget
              ? `осталось из ${formatMoney(totalBudget, group.currency)}${plannedLeft ? ` · ещё по плану ${formatMoney(plannedLeft, group.currency)}` : ''}`
              : 'Бюджет не задан'
          }
        />
      </div>

      {totalBudget > 0 && (
        <div className="card">
          <div className="row-between small" style={{ marginBottom: 6 }}>
            <span className="bold">Бюджет месяца</span>
            <span className={expense + plannedLeft > totalBudget ? 'text-danger bold' : 'muted'}>
              потрачено {formatMoney(expense, group.currency)}
              {plannedLeft > 0 && ` + запланировано ${formatMoney(plannedLeft, group.currency)}`} из {formatMoney(totalBudget, group.currency)}
            </span>
          </div>
          <ProgressBar value={expense + plannedLeft} max={totalBudget} />
          {expense + plannedLeft > totalBudget && (
            <p className="small text-danger mt-8">С учётом планов бюджет будет превышен — стоит пересмотреть траты.</p>
          )}
        </div>
      )}

      <div className="grid grid-2">
        <GoalsCard group={group} role={role} />
        <div className="card">
          <div className="card-header">
            <h3>Ближайшие планы</h3>
          </div>
          {upcoming.length ? (
            <PlanList plans={upcoming} />
          ) : (
            <EmptyState icon="📅" title="Планов пока нет" text="Запланируйте регулярные платежи — они появятся в календаре." />
          )}
        </div>
      </div>

      <div className="grid grid-2">
        <div className="card">
          <div className="card-header">
            <h3>Лимиты по категориям</h3>
            {permissions.setBudgets(role) && canEdit && (
              <button className="btn btn-secondary btn-sm" onClick={() => setBudgetOpen(true)}>
                <Icon name="edit" size={16} /> Настроить
              </button>
            )}
          </div>
          {budgetEntries.length === 0 ? (
            <EmptyState icon="🎯" title="Лимиты не заданы" text="Задайте общий бюджет на месяц и лимиты по категориям." />
          ) : (
            <div className="stack" style={{ gap: 14 }}>
              {budgetEntries.map(([catId, limit]) => {
                const cat = getCategory(catId);
                const spent = byCat[catId] ?? 0;
                return (
                  <div key={catId}>
                    <div className="row-between small" style={{ marginBottom: 6 }}>
                      <span>
                        <Emo e={cat.icon} style={{ color: cat.color }} /> {cat.name}
                      </span>
                      <span className={spent > limit ? 'text-danger bold' : 'muted'}>
                        {formatMoney(spent, group.currency)} / {formatMoney(limit, group.currency)}
                      </span>
                    </div>
                    <ProgressBar value={spent} max={limit} />
                  </div>
                );
              })}
            </div>
          )}
        </div>
        <div className="card">
          <div className="card-header">
            <h3>Структура расходов за месяц</h3>
          </div>
          {Object.keys(byCat).length ? (
            <DonutChart values={byCat} currency={group.currency} />
          ) : (
            <EmptyState icon="🍩" title="Нет расходов в этом месяце" />
          )}
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <h3>{group.hasIncome ? 'Доходы и расходы за полгода' : 'Траты за полгода'}</h3>
        </div>
        <IncomeExpenseChart data={lastMonths(tx)} currency={group.currency} expensesOnly={!group.hasIncome} />
      </div>

      {budgetOpen && <BudgetModal group={group} onClose={() => setBudgetOpen(false)} />}
    </div>
  );
}

function BudgetModal({ group, onClose }: { group: Group; onClose: () => void }) {
  const { setBudgets, setMonthlyBudget, notify } = useApp();
  const expenseCats = CATEGORIES.filter((c) => c.type === 'expense');
  const [values, setValues] = useState<Record<string, string>>(() =>
    Object.fromEntries(expenseCats.map((c) => [c.id, group.budgets[c.id] ? String(group.budgets[c.id]) : ''])),
  );
  const [total, setTotal] = useState(group.monthlyBudget ? String(group.monthlyBudget) : '');
  const categorySum = expenseCats.reduce((s, c) => s + (Number(values[c.id]) || 0), 0);

  const save = async () => {
    const totalValue = Number(total) || 0;
    if (totalValue !== (group.monthlyBudget ?? 0)) {
      const err = await setMonthlyBudget(group.id, totalValue > 0 ? totalValue : null);
      if (err) return notify(err);
    }
    // PUT /budgets заменяет все лимиты разом; категории без значения не ограничены
    const budgets: Record<string, number> = {};
    for (const c of expenseCats) {
      const v = Number(String(values[c.id]).replace(',', '.'));
      if (v > 0) budgets[c.id] = v;
    }
    if (!(await setBudgets(group.id, budgets))) onClose();
  };

  return (
    <Modal
      title="Бюджет на месяц"
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn" onClick={save}>
            Сохранить
          </button>
        </>
      }
    >
      <Field
        label={`Общий бюджет, ${group.currency}`}
        hint={categorySum ? `Если не задан — считается суммой лимитов: ${formatMoney(categorySum, group.currency)}` : 'Сколько группа планирует потратить за месяц'}
      >
        <input
          className="input"
          inputMode="numeric"
          placeholder="не задан"
          value={total}
          onChange={(e) => setTotal(e.target.value.replace(/[^\d]/g, ''))}
        />
      </Field>
      <h4 style={{ margin: '8px 0' }}>Лимиты по категориям</h4>
      <p className="small muted" style={{ marginBottom: 14 }}>
        Оставьте поле пустым, чтобы не ограничивать категорию. Суммы в {group.currency}.
      </p>
      {expenseCats.map((c) => (
        <div className="row-between" key={c.id} style={{ marginBottom: 10 }}>
          <span>
            <Emo e={c.icon} style={{ color: c.color }} /> {c.name}
          </span>
          <input
            className="input"
            style={{ width: 140 }}
            inputMode="numeric"
            placeholder="без лимита"
            value={values[c.id]}
            onChange={(e) => setValues((v) => ({ ...v, [c.id]: e.target.value.replace(/[^\d]/g, '') }))}
          />
        </div>
      ))}
    </Modal>
  );
}

/* ================= Операции ================= */
function TransactionsTab({ group, role }: { group: Group; role: Role }) {
  const { db, getUser, deleteTransaction } = useApp();
  const [filter, setFilter] = useState<'all' | TransactionType>('all');
  const [category, setCategory] = useState('');
  const [search, setSearch] = useState('');
  const [toDelete, setToDelete] = useState<string | null>(null);
  const [limit, setLimit] = useState(60);
  const canDelete = permissions.addTransactions(role) && !group.archived;

  const q = search.trim().toLowerCase();
  const list = db.transactions
    .filter((t) => t.groupId === group.id)
    .filter((t) => filter === 'all' || t.type === filter)
    .filter((t) => !category || t.categoryId === category)
    .filter((t) => !q || t.description.toLowerCase().includes(q) || getCategory(t.categoryId).name.toLowerCase().includes(q))
    .sort((a, b) => b.date.localeCompare(a.date));

  const income = list.filter((t) => t.type === 'income').reduce((s, t) => s + t.amount, 0);
  const expense = list.filter((t) => t.type === 'expense').reduce((s, t) => s + t.amount, 0);
  const cats = CATEGORIES.filter((c) => filter === 'all' || c.type === filter).filter((c) => group.hasIncome || c.type === 'expense');

  // Группировка по дням: «Сегодня», «Вчера», дальше — дата
  const days: { key: string; items: typeof list }[] = [];
  for (const t of list.slice(0, limit)) {
    const key = localDayOf(t.date);
    const last = days[days.length - 1];
    if (last && last.key === key) last.items.push(t);
    else days.push({ key, items: [t] });
  }
  const today = todayIso();
  const yesterday = addDays(today, -1);
  const dayTitle = (key: string) => (key === today ? 'Сегодня' : key === yesterday ? 'Вчера' : formatDay(key));

  return (
    <div className="stack">
      <div className="card stack" style={{ gap: 16 }}>
        <div className="toolbar">
          {group.hasIncome && (
            <Segmented
              value={filter}
              onChange={(v) => {
                setFilter(v);
                setCategory('');
                setLimit(60);
              }}
              options={[
                { value: 'all', label: 'Все' },
                { value: 'income', label: 'Доходы' },
                { value: 'expense', label: 'Расходы' },
              ]}
            />
          )}
          <label className="input-search" style={{ flex: 1, minWidth: 200 }}>
            <Icon name="search" size={18} />
            <input placeholder="Поиск по описанию или категории" value={search} onChange={(e) => setSearch(e.target.value)} />
          </label>
          <select className="select select-pill" value={category} onChange={(e) => setCategory(e.target.value)} aria-label="Категория">
            <option value="">Все категории</option>
            {cats.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </div>
        <div className="op-summary">
          {group.hasIncome && (
            <div className="tile tile-success">
              <span className="small muted">Доходы</span>
              <b className="text-success">{formatMoney(income, group.currency, { sign: true })}</b>
            </div>
          )}
          <div className="tile tile-accent">
            <span className="small muted">{group.hasIncome ? 'Расходы' : 'Потрачено'}</span>
            <b>{formatMoney(-expense, group.currency)}</b>
          </div>
          <div className="tile">
            <span className="small muted">{group.hasIncome ? 'Итог' : 'Операций'}</span>
            <b>{group.hasIncome ? formatMoney(income - expense, group.currency, { sign: true }) : list.length}</b>
          </div>
        </div>
      </div>

      <div className="card">
        {days.length === 0 ? (
          <EmptyState icon="🧾" title={q || category || filter !== 'all' ? 'Ничего не найдено' : 'Операций пока нет'} text="Здесь появятся доходы и расходы группы." />
        ) : (
          days.map((d) => {
            const dayTotal = d.items.reduce((s, t) => s + (t.type === 'income' ? t.amount : -t.amount), 0);
            return (
              <div key={d.key}>
                <div className="day-head">
                  <div className="day-label">{dayTitle(d.key)}</div>
                  <span className="small muted bold">{formatMoney(dayTotal, group.currency, { sign: true })}</span>
                </div>
                <div className="list">
                  {d.items.map((t) => {
                    const cat = getCategory(t.categoryId);
                    const author = getUser(t.authorId);
                    return (
                      <div className="list-item" key={t.id}>
                        <CatIcon cat={cat} className="cat-icon" />
                        <div className="list-item-main">
                          <div className="list-item-title">
                            {t.description || cat.name}
                            {t.requestId && <span className="tag">по запросу</span>}
                          </div>
                          <div className="list-item-sub">
                            {cat.name} · {author?.firstName ?? '—'}
                          </div>
                        </div>
                        <div className={`bold nowrap ${t.type === 'income' ? 'text-success' : ''}`}>
                          {formatMoney(t.type === 'income' ? t.amount : -t.amount, group.currency, { sign: true })}
                        </div>
                        {canDelete && (
                          <button className="icon-action" title="Удалить" aria-label="Удалить операцию" onClick={() => setToDelete(t.id)}>
                            <Icon name="trash" size={18} />
                          </button>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            );
          })
        )}
        {list.length > limit && (
          <div className="text-center mt-16">
            <button className="btn btn-secondary" onClick={() => setLimit((l) => l + 60)}>
              Показать ещё ({list.length - limit})
            </button>
          </div>
        )}
      </div>
      {toDelete && (
        <ConfirmModal
          title="Удалить операцию?"
          text="Операция будет удалена из истории группы."
          confirmLabel="Удалить"
          danger
          onConfirm={() => deleteTransaction(toDelete)}
          onClose={() => setToDelete(null)}
        />
      )}
    </div>
  );
}

/* ================= Запросы ================= */
function RequestsTab({ group, role }: { group: Group; role: Role }) {
  const { db, currentUser } = useApp();
  const [open, setOpen] = useState(false);
  const [status, setStatus] = useState<'pending' | 'done'>('pending');
  const all = db.requests
    .filter((r) => r.groupId === group.id)
    .filter((r) => role !== 'child' || r.authorId === currentUser?.id)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  const list = all.filter((r) => (status === 'pending' ? r.status === 'pending' : r.status !== 'pending'));

  return (
    <div className="stack">
      <div className="row-between wrap">
        <Segmented
          value={status}
          onChange={setStatus}
          options={[
            { value: 'pending', label: `Ожидают (${all.filter((r) => r.status === 'pending').length})` },
            { value: 'done', label: 'Рассмотренные' },
          ]}
        />
        {permissions.createRequests(role) && (
          <button className="btn" onClick={() => setOpen(true)}>
            + Новый запрос
          </button>
        )}
      </div>
      {list.length === 0 ? (
        <div className="card">
          <EmptyState
            icon="🛍️"
            title={status === 'pending' ? 'Нет запросов на рассмотрении' : 'Пока ничего не рассмотрено'}
            text={role === 'child' ? 'Хотите что-то купить? Отправьте запрос родителям.' : 'Здесь появятся запросы детей на покупку.'}
          />
        </div>
      ) : (
        list.map((r) => <RequestCard key={r.id} request={r} />)
      )}
      {open && <RequestModal groups={[group]} onClose={() => setOpen(false)} />}
    </div>
  );
}

/* ================= Участники ================= */
function MembersTab({ group, role }: { group: Group; role: Role }) {
  const { getUser, currentUser, setMemberRole, setMemberLimit, removeMember, regenerateInvite, leaveGroup } = useApp();
  const navigate = useNavigate();
  const [copied, setCopied] = useState(false);
  const [confirm, setConfirm] = useState<null | { type: 'remove'; userId: string } | { type: 'leave' } | { type: 'leader'; userId: string }>(null);
  const [error, setError] = useState<string | null>(null);
  const canManage = permissions.manageMembers(role);

  const copy = () => {
    navigator.clipboard?.writeText(group.inviteCode).catch(() => undefined);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  return (
    <div className="grid grid-main">
      <div className="card">
        <div className="card-header">
          <h3>Участники ({group.members.length})</h3>
        </div>
        {error && <div className="alert alert-error">{error}</div>}
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Участник</th>
                <th>Роль</th>
                <th>Лимит/мес</th>
                <th>В группе с</th>
                {canManage && <th />}
              </tr>
            </thead>
            <tbody>
              {group.members.map((m) => {
                const u = getUser(m.userId);
                const isMe = m.userId === currentUser?.id;
                const editable = canManage && !isMe && m.role !== 'leader';
                return (
                  <tr key={m.userId}>
                    <td>
                      <div className="row">
                        <Avatar user={u} size={32} />
                        <div>
                          <div className="bold">
                            {u?.firstName} {u?.lastName} {isMe && <span className="muted small">(вы)</span>}
                          </div>
                          <div className="small muted">{u?.email}</div>
                        </div>
                      </div>
                    </td>
                    <td>
                      {editable ? (
                        <select
                          className="select"
                          style={{ width: 140 }}
                          value={m.role}
                          onChange={(e) => {
                            const r = e.target.value as Role;
                            if (r === 'leader') setConfirm({ type: 'leader', userId: m.userId });
                            else setMemberRole(group.id, m.userId, r);
                          }}
                        >
                          {(Object.keys(ROLE_LABELS) as Role[]).map((r) => (
                            <option key={r} value={r}>
                              {ROLE_LABELS[r]}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <RoleBadge role={m.role} />
                      )}
                    </td>
                    <td>
                      {m.role === 'child' && canManage ? (
                        <input
                          className="input"
                          style={{ width: 110 }}
                          inputMode="numeric"
                          placeholder="—"
                          defaultValue={m.monthlyLimit ?? ''}
                          onBlur={(e) => {
                            const v = Number(e.target.value);
                            setMemberLimit(group.id, m.userId, v > 0 ? v : undefined);
                          }}
                        />
                      ) : m.monthlyLimit ? (
                        formatMoney(m.monthlyLimit, group.currency)
                      ) : (
                        <span className="muted">—</span>
                      )}
                    </td>
                    <td className="small muted nowrap">{formatDate(m.joinedAt)}</td>
                    {canManage && (
                      <td>
                        {editable && (
                          <button className="btn btn-ghost btn-sm" onClick={() => setConfirm({ type: 'remove', userId: m.userId })}>
                            Исключить
                          </button>
                        )}
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
        {!canManage && (
          <div className="mt-16">
            <button className="btn btn-secondary btn-sm" onClick={() => setConfirm({ type: 'leave' })}>
              <Icon name="logout" size={16} /> Покинуть группу
            </button>
          </div>
        )}
      </div>

      <div className="stack">
        {(permissions.manageMembers(role) || role === 'parent') && group.inviteCode ? (
          <div className="card">
            <h3>Пригласить участника</h3>
            <p className="small muted mt-8">Отправьте код — участник введёт его на странице «Мои группы».</p>
            <div className="row mt-16">
              <div className="code-box" style={{ flex: 1 }}>
                {group.inviteCode}
              </div>
              <button className="btn btn-secondary" onClick={copy}>
                <Icon name={copied ? 'check' : 'copy'} size={18} />
              </button>
            </div>
            {canManage && (
              <button className="btn btn-ghost btn-sm mt-8" onClick={() => regenerateInvite(group.id)}>
                <Icon name="refresh" size={16} /> Сгенерировать новый код
              </button>
            )}
          </div>
        ) : null}
        <div className="card">
          <h3>Права ролей</h3>
          <table className="table mt-8 small">
            <thead>
              <tr>
                <th>Действие</th>
                <th title="Лидер"><Icon name="crown" /></th>
                <th title="Родитель"><Icon name="user" /></th>
                <th title="Ребёнок"><Icon name="child" /></th>
              </tr>
            </thead>
            <tbody>
              {[
                ['Видеть бюджет', true, true, true],
                ['Доходы и расходы', true, true, false],
                ['Бюджет, лимиты, планы и цели', true, true, false],
                ['Одобрять запросы', true, true, false],
                ['Просить покупку', false, false, true],
                ['Управлять участниками', true, false, false],
                ['Архив и удаление группы', true, false, false],
              ].map(([label, ...cells]) => (
                <tr key={String(label)}>
                  <td>{label}</td>
                  {cells.map((c, i) => (
                    <td key={i}>{c ? <Icon name="check-circle" style={{ color: 'var(--success)' }} /> : '—'}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {confirm?.type === 'remove' && (
        <ConfirmModal
          title="Исключить участника?"
          text={`${getUser(confirm.userId)?.firstName ?? 'Участник'} потеряет доступ к бюджету группы.`}
          confirmLabel="Исключить"
          danger
          onConfirm={() => removeMember(group.id, confirm.userId)}
          onClose={() => setConfirm(null)}
        />
      )}
      {confirm?.type === 'leader' && (
        <ConfirmModal
          title="Передать роль лидера?"
          text={`${getUser(confirm.userId)?.firstName ?? 'Участник'} станет лидером группы, а вы получите роль «Родитель».`}
          confirmLabel="Передать"
          onConfirm={() => setMemberRole(group.id, confirm.userId, 'leader')}
          onClose={() => setConfirm(null)}
        />
      )}
      {confirm?.type === 'leave' && (
        <ConfirmModal
          title="Покинуть группу?"
          text="Вы потеряете доступ к бюджету. Вернуться можно будет только по новому приглашению."
          confirmLabel="Покинуть"
          danger
          onConfirm={async () => {
            const err = await leaveGroup(group.id);
            if (err) setError(err);
            else navigate('/groups');
          }}
          onClose={() => setConfirm(null)}
        />
      )}
    </div>
  );
}

/* ================= Цели накоплений ================= */
function GoalsCard({ group, role }: { group: Group; role: Role }) {
  const { deleteGoal } = useApp();
  const [modal, setModal] = useState<null | { type: 'new' } | { type: 'edit' | 'deposit' | 'delete'; goal: Goal }>(null);
  const canManage = permissions.manageGoals(role) && !group.archived;

  return (
    <div className="card">
      <div className="card-header">
        <h3>Цели накоплений</h3>
        {canManage && (
          <button className="btn btn-secondary btn-sm" onClick={() => setModal({ type: 'new' })}>
            + Цель
          </button>
        )}
      </div>
      {group.goals.length === 0 ? (
        <EmptyState icon="🐷" title="Целей пока нет" text="Копите на отпуск, технику или подарок и отслеживайте прогресс." />
      ) : (
        <div className="stack" style={{ gap: 14 }}>
          {group.goals.map((g) => {
            const done = g.savedAmount >= g.targetAmount;
            const percent = Math.min(100, Math.round((g.savedAmount / g.targetAmount) * 100));
            return (
              <div key={g.id}>
                <div className="row-between" style={{ marginBottom: 6 }}>
                  <span className="bold">
                    <Emo e={g.icon} /> {g.title} {done && <Icon name="sparkles" />}
                  </span>
                  {canManage && (
                    <span className="row" style={{ gap: 2 }}>
                      <button className="icon-action" title="Отложить или забрать" aria-label="Отложить или забрать" onClick={() => setModal({ type: 'deposit', goal: g })}>
                        <Icon name="wallet" size={16} />
                      </button>
                      <button className="icon-action" title="Изменить" aria-label="Изменить цель" onClick={() => setModal({ type: 'edit', goal: g })}>
                        <Icon name="edit" size={16} />
                      </button>
                      <button className="icon-action" title="Удалить" aria-label="Удалить цель" onClick={() => setModal({ type: 'delete', goal: g })}>
                        <Icon name="trash" size={16} />
                      </button>
                    </span>
                  )}
                </div>
                <ProgressBar value={g.savedAmount} max={g.targetAmount} color={done ? 'var(--success)' : undefined} />
                <div className="row-between small muted mt-8">
                  <span>
                    {formatMoney(g.savedAmount, group.currency)} из {formatMoney(g.targetAmount, group.currency)} · {percent}%
                  </span>
                  {g.deadline && <span>до {formatDay(g.deadline)}</span>}
                </div>
              </div>
            );
          })}
        </div>
      )}
      {modal?.type === 'new' && <GoalModal group={group} onClose={() => setModal(null)} />}
      {modal?.type === 'edit' && <GoalModal group={group} goal={modal.goal} onClose={() => setModal(null)} />}
      {modal?.type === 'deposit' && <GoalDepositModal group={group} goal={modal.goal} onClose={() => setModal(null)} />}
      {modal?.type === 'delete' && (
        <ConfirmModal
          title={`Удалить цель «${modal.goal.title}»?`}
          text="Цель и накопленная по ней сумма исчезнут из группы. Операции группы это не затронет."
          confirmLabel="Удалить"
          danger
          onConfirm={() => deleteGoal(group.id, modal.goal.id)}
          onClose={() => setModal(null)}
        />
      )}
    </div>
  );
}

/* ================= Планы ================= */
function PlansTab({ group, role }: { group: Group; role: Role }) {
  const { db } = useApp();
  const [open, setOpen] = useState(false);
  const [filter, setFilter] = useState<'all' | TransactionType>('all');
  const all = db.plans
    .filter((p) => p.groupId === group.id)
    .sort((a, b) => Number(b.active) - Number(a.active) || a.nextDate.localeCompare(b.nextDate));
  const list = all.filter((p) => filter === 'all' || p.type === filter);
  const monthly = (type: TransactionType) =>
    all
      .filter((p) => p.active && p.type === type)
      .reduce((s, p) => s + (p.repeat === 'weekly' ? (p.amount * 52) / 12 : p.repeat === 'monthly' ? p.amount : 0), 0);

  return (
    <div className="stack">
      <div className="grid grid-3">
        <StatCard icon="🔁" label="Регулярные траты в месяц" value={formatMoney(monthly('expense'), group.currency)} hint="по активным планам" />
        {group.hasIncome && (
          <StatCard
            icon="💼"
            label="Регулярные доходы в месяц"
            value={<span className="text-success">{formatMoney(monthly('income'), group.currency)}</span>}
          />
        )}
        <StatCard icon="📅" label="Всего планов" value={all.length} hint={`${all.filter((p) => !p.active).length} на паузе`} />
      </div>
      <div className="card">
        <div className="row-between wrap" style={{ marginBottom: 16 }}>
          {group.hasIncome ? (
            <Segmented
              value={filter}
              onChange={setFilter}
              options={[
                { value: 'all', label: 'Все' },
                { value: 'expense', label: 'Расходы' },
                { value: 'income', label: 'Доходы' },
              ]}
            />
          ) : (
            <span />
          )}
          {permissions.managePlans(role) && !group.archived && (
            <button className="btn" onClick={() => setOpen(true)}>
              + Новый план
            </button>
          )}
        </div>
        {list.length === 0 ? (
          <EmptyState
            icon="📅"
            title="Планов нет"
            text="Коммуналка, зарплата, подписки, подарки — запланируйте их заранее, и они появятся в календаре."
          />
        ) : (
          <PlanList plans={list} />
        )}
      </div>
      {open && <PlanModal groups={[group]} onClose={() => setOpen(false)} />}
    </div>
  );
}

/* ================= Настройки (лидер) ================= */
function SettingsTab({ group }: { group: Group }) {
  const { updateGroup, deleteGroup, setArchived } = useApp();
  const navigate = useNavigate();
  const [name, setName] = useState(group.name);
  const [description, setDescription] = useState(group.description);
  const [icon, setIcon] = useState(group.icon);
  const [currency, setCurrency] = useState(group.currency);
  const [hasIncome, setHasIncome] = useState(group.hasIncome);
  const [saved, setSaved] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const personal = group.type === 'personal';

  if (group.archived) {
    return (
      <div className="card">
        <h3>Группа в архиве</h3>
        <p className="muted mt-8">
          Архивная группа не занимает место в лимите групп. Верните её, чтобы снова записывать операции и приглашать участников.
        </p>
        <div className="row mt-16">
          <button className="btn" onClick={() => setArchived(group.id, false)}>
            <Icon name="share" size={16} /> Вернуть из архива
          </button>
          <button className="btn btn-danger" onClick={() => setConfirmDelete(true)}>
            Удалить группу
          </button>
        </div>
        {confirmDelete && (
          <ConfirmModal
            title={`Удалить «${group.name}»?`}
            text="Это действие нельзя отменить."
            confirmLabel="Удалить навсегда"
            danger
            onConfirm={async () => {
              if (!(await deleteGroup(group.id))) navigate('/groups');
            }}
            onClose={() => setConfirmDelete(false)}
          />
        )}
      </div>
    );
  }

  return (
    <div className="grid grid-2">
      <div className="card">
        <h3 style={{ marginBottom: 16 }}>Основное</h3>
        {saved && <div className="alert alert-success">Изменения сохранены</div>}
        <Field label="Иконка">
          <div className="icon-picker">
            {GROUP_ICONS.map((i) => (
              <button type="button" key={i} className={i === icon ? 'active' : ''} onClick={() => setIcon(i)} aria-label="Иконка">
                <Emo e={i} size={20} />
              </button>
            ))}
          </div>
        </Field>
        <Field label="Название">
          <input className="input" value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Описание">
          <textarea className="textarea" value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
        <Field label="Валюта группы" hint={currency !== group.currency ? 'Существующие суммы не пересчитываются автоматически' : undefined}>
          <select className="select" value={currency} onChange={(e) => setCurrency(e.target.value)}>
            {CURRENCIES.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </Field>
        <IncomeCheckbox checked={hasIncome} onChange={setHasIncome} />
        {!hasIncome && group.hasIncome && (
          <p className="small muted" style={{ marginTop: -8, marginBottom: 14 }}>
            Уже записанные доходы останутся в истории, но новые добавить будет нельзя.
          </p>
        )}
        <button
          className="btn"
          disabled={!name.trim()}
          onClick={async () => {
            if (await updateGroup(group.id, { name: name.trim(), description: description.trim(), icon, currency, hasIncome })) return;
            setSaved(true);
            setTimeout(() => setSaved(false), 2000);
          }}
        >
          Сохранить
        </button>
      </div>
      {personal ? (
        <div className="card">
          <h3>Личный счёт</h3>
          <p className="muted mt-8">
            Личный счёт создаётся автоматически при регистрации и есть только у вас: в нём нет участников и приглашений,
            его нельзя удалить или архивировать. Он не занимает место в лимите групп.
          </p>
        </div>
      ) : (
        <div className="stack">
          <div className="card">
            <h3>Архив</h3>
            <p className="muted mt-8">
              Закончилась поездка или ремонт? Перенесите группу в архив: история сохранится, изменения будут недоступны, и
              группа перестанет занимать место в лимите.
            </p>
            <button className="btn btn-secondary mt-16" onClick={() => setConfirmArchive(true)}>
              <Icon name="archive" size={16} /> Перенести в архив
            </button>
          </div>
          <div className="card" style={{ borderColor: 'var(--danger)' }}>
            <h3 className="text-danger">Опасная зона</h3>
            <p className="muted mt-8">
              Удаление группы безвозвратно удалит все операции, планы, цели и запросы. Участники потеряют доступ.
            </p>
            <button className="btn btn-danger mt-16" onClick={() => setConfirmDelete(true)}>
              Удалить группу
            </button>
          </div>
        </div>
      )}
      {confirmArchive && (
        <ConfirmModal
          title={`Перенести «${group.name}» в архив?`}
          text="Новые операции, планы и запросы станут недоступны, код приглашения перестанет работать. Группу можно вернуть в любой момент."
          confirmLabel="В архив"
          onConfirm={() => setArchived(group.id, true)}
          onClose={() => setConfirmArchive(false)}
        />
      )}
      {confirmDelete && (
        <ConfirmModal
          title={`Удалить «${group.name}»?`}
          text="Это действие нельзя отменить."
          confirmLabel="Удалить навсегда"
          danger
          onConfirm={async () => {
            if (!(await deleteGroup(group.id))) navigate('/groups');
          }}
          onClose={() => setConfirmDelete(false)}
        />
      )}
    </div>
  );
}
