import { useState } from 'react';
import { Link } from 'react-router-dom';
import type { Group, PurchaseRequest, TransactionType } from '../types';
import { useApp } from '../context/AppContext';
import { useRates } from '../context/RatesContext';
import { CurrencyWidget } from '../components/CurrencyWidget';
import { RequestModal, TransactionModal } from '../components/modals';
import { CatIcon, Emo, Icon } from '../components/Icon';
import { Avatar, AvatarStack, EmptyState, Modal, RoleBadge } from '../components/ui';
import { MAX_GROUPS, getCategory } from '../utils/constants';
import { addDays, isoDate, planOccurrences, todayIso } from '../utils/calendar';
import { formatMoney, isSameMonth, pluralize } from '../utils/format';
import { getRole, permissions } from '../utils/permissions';
import { balanceOf, monthBudgetOf } from '../utils/stats';

const MONTHS_SHORT = ['янв', 'фев', 'мар', 'апр', 'май', 'июн', 'июл', 'авг', 'сен', 'окт', 'ноя', 'дек'];

function greeting(): string {
  const h = new Date().getHours();
  if (h < 5) return 'Доброй ночи';
  if (h < 12) return 'Доброе утро';
  if (h < 18) return 'Добрый день';
  return 'Добрый вечер';
}

export function DashboardPage() {
  const { currentUser, myGroups, db, getUser } = useApp();
  const { convert } = useRates();
  const [requestOpen, setRequestOpen] = useState(false);
  const [txModal, setTxModal] = useState<TransactionType | null>(null);
  if (!currentUser) return null;

  const base = currentUser.baseCurrency;
  const groupIds = myGroups.map((g) => g.id);
  const groupCurrency = (id: string) => db.groups.find((g) => g.id === id)?.currency ?? base;
  const myTx = db.transactions.filter((t) => groupIds.includes(t.groupId));
  const today = todayIso();

  // Сводка в основной валюте пользователя
  const toBase = (amount: number, groupId: string) => convert(amount, groupCurrency(groupId), base);
  // Баланс считается только по группам с доходами: у групп «только траты» баланса нет
  const incomeGroups = myGroups.filter((g) => g.hasIncome);
  const totalBalance = incomeGroups.reduce((s, g) => s + toBase(balanceOf(myTx.filter((t) => t.groupId === g.id)), g.id), 0);
  const monthTx = myTx.filter((t) => isSameMonth(t.date));
  const monthIncome = monthTx.filter((t) => t.type === 'income').reduce((s, t) => s + toBase(t.amount, t.groupId), 0);
  const monthExpense = monthTx.filter((t) => t.type === 'expense').reduce((s, t) => s + toBase(t.amount, t.groupId), 0);

  // Прогноз на конец месяца — как в календаре: факт плюс все платежи по планам до конца месяца
  const now = new Date();
  const monthStart = isoDate(new Date(now.getFullYear(), now.getMonth(), 1));
  const monthEnd = isoDate(new Date(now.getFullYear(), now.getMonth() + 1, 0));
  const activeGroupIds = myGroups.filter((g) => !g.archived).map((g) => g.id);
  let plannedIncome = 0;
  let plannedExpense = 0;
  for (const p of db.plans) {
    if (!activeGroupIds.includes(p.groupId)) continue;
    const n = planOccurrences(p, monthStart, monthEnd).length;
    if (!n) continue;
    if (p.type === 'income') plannedIncome += toBase(p.amount * n, p.groupId);
    else plannedExpense += toBase(p.amount * n, p.groupId);
  }
  const forecast = monthIncome + plannedIncome - monthExpense - plannedExpense;

  const childGroups = myGroups.filter((g) => getRole(g, currentUser.id) === 'child');
  const writableGroups = myGroups.filter((g) => {
    const r = getRole(g, currentUser.id);
    return r && permissions.addTransactions(r) && !g.archived;
  });
  const reviewGroups = myGroups.filter((g) => {
    const r = getRole(g, currentUser.id);
    return r && permissions.reviewRequests(r);
  });
  const pending = db.requests.filter((r) => r.status === 'pending' && reviewGroups.some((g) => g.id === r.groupId));
  const myRequests = db.requests.filter((r) => r.authorId === currentUser.id);
  const isOnlyChild = myGroups.length > 0 && childGroups.length === myGroups.length;

  // Группа для карточек «Бюджет» и «Копим»: первая общая группа с бюджетом, иначе первая с целями
  const budgetGroup =
    myGroups.find((g) => !g.archived && g.type === 'shared' && monthBudgetOf(g) > 0) ??
    myGroups.find((g) => !g.archived && monthBudgetOf(g) > 0);
  const goals = myGroups
    .filter((g) => !g.archived)
    .flatMap((g) => g.goals.map((goal) => ({ goal, group: g })))
    .sort((a, b) => b.goal.savedAmount / b.goal.targetAmount - a.goal.savedAmount / a.goal.targetAmount)
    .slice(0, 3);

  // Ближайшие платежи на две недели вперёд (и просроченные)
  const horizon = addDays(today, 14);
  const upcomingPlans = db.plans
    .filter((p) => p.active && activeGroupIds.includes(p.groupId) && p.nextDate <= horizon)
    .sort((a, b) => a.nextDate.localeCompare(b.nextDate))
    .slice(0, 5);

  const recent = [...myTx].sort((a, b) => b.date.localeCompare(a.date)).slice(0, 4);

  if (myGroups.length === 0) {
    return (
      <div className="card">
        <EmptyState
          icon="👨‍👩‍👧"
          title="У вас пока нет финансовых групп"
          text={`Создайте группу или вступите по коду приглашения. Можно состоять максимум в ${MAX_GROUPS} группах.`}
          action={
            <Link to="/groups" className="btn">
              Перейти к группам
            </Link>
          }
        />
      </div>
    );
  }

  return (
    <div className="stack">
      <section className="grid grid-3">
        <div className="hero card-hero span-2">
          <div className="stack" style={{ gap: 6 }}>
            <h1 style={{ fontSize: 22, fontWeight: 700 }}>
              {greeting()}, {currentUser.firstName}! {incomeGroups.length ? 'В ваших копилках' : 'Траты за месяц'}
            </h1>
            <div className="hero-amount">{formatMoney(incomeGroups.length ? totalBalance : monthExpense, base)}</div>
            <div style={{ fontWeight: 700 }}>
              {incomeGroups.length
                ? `До конца месяца останется примерно ${formatMoney(forecast, base, { sign: true })}`
                : `Ещё по планам до конца месяца ${formatMoney(plannedExpense, base)}`}
            </div>
            <div className="small" style={{ opacity: 0.9 }}>
              {now.toLocaleDateString('ru-RU', { weekday: 'long', day: 'numeric', month: 'long' })} · сводка по{' '}
              {myGroups.length} {pluralize(myGroups.length, ['группе', 'группам', 'группам'])} в {base}
            </div>
          </div>
          <div className="row wrap">
            {childGroups.length > 0 && (
              <button className="btn btn-light" onClick={() => setRequestOpen(true)}>
                <Icon name="bag" size={18} /> Попросить покупку
              </button>
            )}
            {!isOnlyChild && writableGroups.length > 0 && (
              <>
                {writableGroups.some((g) => g.hasIncome) && (
                  <button className="btn btn-light" onClick={() => setTxModal('income')}>
                    <Icon name="plus" size={18} /> Доход
                  </button>
                )}
                <button className="btn btn-accent" onClick={() => setTxModal('expense')}>
                  <Icon name="minus" size={18} /> Расход
                </button>
              </>
            )}
          </div>
        </div>

        {pending.length > 0 ? (
          <PendingCard request={pending[0]} total={pending.length} />
        ) : childGroups.length > 0 ? (
          <ChildLimitCard groups={childGroups} onAsk={() => setRequestOpen(true)} myPending={myRequests.filter((r) => r.status === 'pending').length} />
        ) : (
          <div className="card stack" style={{ gap: 12 }}>
            <h3>Запросы на покупку</h3>
            <div className="row">
              <div className="group-icon">
                <Icon name="check-circle" size={24} />
              </div>
              <p className="muted">Новых запросов нет — всё рассмотрено.</p>
            </div>
            <Link to="/requests" className="small">
              Все запросы →
            </Link>
          </div>
        )}
      </section>

      <section className="grid grid-3">
        {budgetGroup ? <BudgetCard group={budgetGroup} /> : <NoBudgetCard />}

        <div className="card stack" style={{ gap: 16 }}>
          <div className="row-between">
            <h3>Копим вместе</h3>
            {goals[0] && (
              <Link to={`/groups/${goals[0].group.id}`} className="small">
                Все цели →
              </Link>
            )}
          </div>
          {goals.length === 0 ? (
            <p className="muted">Целей пока нет. Добавьте цель на вкладке «Обзор» в группе — например, отпуск или новый ноутбук.</p>
          ) : (
            goals.map(({ goal, group }) => {
              const pct = Math.min(100, (goal.savedAmount / goal.targetAmount) * 100);
              return (
                <Link key={goal.id} to={`/groups/${group.id}`} style={{ color: 'inherit', fontWeight: 'inherit', textDecoration: 'none' }}>
                  <div className="row-between" style={{ marginBottom: 6 }}>
                    <b className="row" style={{ gap: 6 }}>
                      <Emo e={goal.icon} size={16} /> {goal.title}
                    </b>
                    <span className="muted small nowrap">
                      {formatMoney(goal.savedAmount, group.currency)} из {formatMoney(goal.targetAmount, group.currency)}
                    </span>
                  </div>
                  <div className="goal-bar">
                    <div style={{ width: `${pct}%` }} />
                  </div>
                </Link>
              );
            })
          )}
        </div>

        <div className="card stack" style={{ gap: 12 }}>
          <div className="row-between">
            <h3>Скоро платить</h3>
            <Link to="/calendar" className="small">
              Календарь →
            </Link>
          </div>
          {upcomingPlans.length === 0 ? (
            <p className="muted">На ближайшие две недели ничего не запланировано.</p>
          ) : (
            upcomingPlans.map((p) => {
              const d = new Date(`${p.nextDate}T00:00:00`);
              const overdue = p.nextDate < today;
              const soon = p.nextDate <= addDays(today, 1);
              return (
                <Link to="/calendar" key={p.id} className="row" style={{ color: 'inherit', fontWeight: 'inherit', textDecoration: 'none', gap: 12 }}>
                  <div className={`date-badge ${overdue ? 'late' : p.type === 'income' ? 'good' : soon ? 'hot' : ''}`}>
                    {d.getDate()}
                    <small>{MONTHS_SHORT[d.getMonth()]}</small>
                  </div>
                  <div className="list-item-main">
                    <div className="list-item-title">{p.title}</div>
                    {overdue && <div className="small text-danger bold">Просрочен</div>}
                  </div>
                  <b className={`nowrap ${p.type === 'income' ? 'text-success' : ''}`}>
                    {formatMoney(p.type === 'income' ? p.amount : -p.amount, groupCurrency(p.groupId), { sign: true })}
                  </b>
                </Link>
              );
            })
          )}
        </div>
      </section>

      <section className="grid grid-main">
        <div className="card">
          <div className="card-header">
            <h3>Мои группы</h3>
            <Link to="/groups" className="small">
              Все группы →
            </Link>
          </div>
          <div className="grid grid-2" style={{ gap: 14 }}>
            {myGroups
              .filter((g) => !g.archived)
              .map((g) => {
                const role = getRole(g, currentUser.id)!;
                const gtx = db.transactions.filter((t) => t.groupId === g.id);
                const spent = gtx.filter((t) => t.type === 'expense' && isSameMonth(t.date)).reduce((s, t) => s + t.amount, 0);
                return (
                  <Link key={g.id} to={`/groups/${g.id}`} className="op-tile card-link">
                    <div className="row">
                      <div className="group-icon">
                        <Emo e={g.icon} size={24} />
                      </div>
                      <div className="list-item-main">
                        <div className="list-item-title">{g.name}</div>
                        {g.type === 'personal' ? <span className="badge badge-info">Личный</span> : <RoleBadge role={role} />}
                      </div>
                    </div>
                    <div className="row-between mt-16">
                      <div>
                        <div className="small muted">{g.hasIncome ? 'Баланс' : 'Потрачено за месяц'}</div>
                        <div className="bold" style={{ fontSize: 18 }}>
                          {formatMoney(g.hasIncome ? balanceOf(gtx) : spent, g.currency)}
                        </div>
                      </div>
                      <AvatarStack users={g.members.map((m) => getUser(m.userId))} />
                    </div>
                  </Link>
                );
              })}
          </div>
        </div>
        <CurrencyWidget base={base} />
      </section>

      <section className="card stack" style={{ gap: 14 }}>
        <div className="row-between">
          <h3>Последние операции</h3>
          <Link to="/analytics" className="small">
            Аналитика →
          </Link>
        </div>
        {recent.length === 0 ? (
          <p className="muted">Операций пока нет.</p>
        ) : (
          <div className="op-tiles">
            {recent.map((t) => {
              const cat = getCategory(t.categoryId);
              const author = getUser(t.authorId);
              return (
                <div className="op-tile" key={t.id}>
                  <div className="row-between" style={{ alignItems: 'flex-start' }}>
                    <div className={`op-tile-amount ${t.type === 'income' ? 'text-success' : ''}`}>
                      {formatMoney(t.type === 'income' ? t.amount : -t.amount, groupCurrency(t.groupId), { sign: true })}
                    </div>
                    <CatIcon cat={cat} size={18} />
                  </div>
                  <div className="list-item-title mt-8">{t.description || cat.name}</div>
                  <div className="small muted">
                    {author?.firstName ?? '—'} · {t.requestId ? 'по запросу' : cat.name.toLowerCase()}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {requestOpen && <RequestModal groups={childGroups} onClose={() => setRequestOpen(false)} />}
      {txModal && writableGroups[0] && (
        <TransactionModal
          group={(txModal === 'income' ? writableGroups.find((g) => g.hasIncome) : undefined) ?? writableGroups[0]}
          groups={txModal === 'income' ? writableGroups.filter((g) => g.hasIncome) : writableGroups}
          initialType={txModal}
          onClose={() => setTxModal(null)}
        />
      )}
    </div>
  );
}

/** Первый запрос на покупку, который ждёт решения, — прямо на главной */
function PendingCard({ request, total }: { request: PurchaseRequest; total: number }) {
  const { db, getUser, reviewRequest } = useApp();
  const [review, setReview] = useState<null | 'approve' | 'reject'>(null);
  const [comment, setComment] = useState('');
  const author = getUser(request.authorId);
  const currency = db.groups.find((g) => g.id === request.groupId)?.currency ?? 'RUB';

  return (
    <div className="card stack" style={{ gap: 12 }}>
      <div className="row">
        <Avatar user={author} size={42} />
        <div>
          <div className="bold">{author?.firstName ?? 'Участник'} просит купить</div>
          <div className="small muted">
            {total} {pluralize(total, ['запрос ждёт', 'запроса ждут', 'запросов ждут'])} вашего ответа
          </div>
        </div>
      </div>
      <div className="tile">
        <div className="bold">{request.title}</div>
        <div className="small muted">
          {formatMoney(request.amount, currency)}
          {request.comment && ` · «${request.comment}»`}
        </div>
      </div>
      <div className="row">
        <button className="btn btn-success" style={{ flex: 1 }} onClick={() => setReview('approve')}>
          Да, купим
        </button>
        <button className="btn btn-secondary" style={{ flex: 1 }} onClick={() => setReview('reject')}>
          Не сейчас
        </button>
      </div>
      {total > 1 && (
        <Link to="/requests" className="small">
          Все запросы →
        </Link>
      )}
      {review && (
        <Modal
          title={review === 'approve' ? 'Одобрить покупку' : 'Отклонить запрос'}
          onClose={() => setReview(null)}
          footer={
            <>
              <button className="btn btn-secondary" onClick={() => setReview(null)}>
                Отмена
              </button>
              <button
                className={`btn ${review === 'approve' ? 'btn-success' : 'btn-danger'}`}
                onClick={async () => {
                  await reviewRequest(request.id, review === 'approve', comment.trim());
                  setReview(null);
                }}
              >
                {review === 'approve' ? 'Одобрить' : 'Отклонить'}
              </button>
            </>
          }
        >
          <p style={{ marginBottom: 12 }}>
            «{request.title}» — <b>{formatMoney(request.amount, currency)}</b>
          </p>
          {review === 'approve' && <div className="alert alert-info">Сумма будет автоматически записана в расходы группы.</div>}
          <textarea
            className="textarea"
            placeholder={review === 'approve' ? 'Комментарий (необязательно)' : 'Объясните причину отказа'}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
          />
        </Modal>
      )}
    </div>
  );
}

/** Для ребёнка: сколько одобрено в этом месяце и личный лимит */
function ChildLimitCard({ groups, onAsk, myPending }: { groups: Group[]; onAsk: () => void; myPending: number }) {
  const { db, currentUser } = useApp();
  const g = groups[0];
  const limit = g.members.find((m) => m.userId === currentUser?.id)?.monthlyLimit;
  const spent = db.requests
    .filter((r) => r.groupId === g.id && r.authorId === currentUser?.id && r.status === 'approved' && r.reviewedAt && isSameMonth(r.reviewedAt))
    .reduce((s, r) => s + r.amount, 0);
  const pct = limit ? Math.min(100, (spent / limit) * 100) : 0;
  return (
    <div className="card stack" style={{ gap: 12 }}>
      <h3>Мой лимит на месяц</h3>
      {limit !== undefined ? (
        <>
          <div className="bold" style={{ fontSize: 22 }}>
            {formatMoney(spent, g.currency)} <span className="muted small">из {formatMoney(limit, g.currency)}</span>
          </div>
          <div className="goal-bar">
            <div style={{ width: `${pct}%`, background: spent > limit ? 'var(--danger)' : 'var(--primary)' }} />
          </div>
        </>
      ) : (
        <p className="muted">Лимит не задан — родители решают по каждому запросу.</p>
      )}
      <p className="small muted">{myPending ? `${myPending} ${pluralize(myPending, ['запрос ждёт', 'запроса ждут', 'запросов ждут'])} решения` : 'Ожидающих запросов нет'}</p>
      <button className="btn" onClick={onAsk}>
        <Icon name="bag" size={18} /> Попросить покупку
      </button>
    </div>
  );
}

/** Бюджет месяца группы: кольцо «потрачено + по плану» и лимиты категорий */
function BudgetCard({ group }: { group: Group }) {
  const { db } = useApp();
  const now = new Date();
  const monthStart = isoDate(new Date(now.getFullYear(), now.getMonth(), 1));
  const monthEnd = isoDate(new Date(now.getFullYear(), now.getMonth() + 1, 0));
  const budget = monthBudgetOf(group);
  const tx = db.transactions.filter((t) => t.groupId === group.id && t.type === 'expense' && isSameMonth(t.date));
  const spent = tx.reduce((s, t) => s + t.amount, 0);
  const planned = db.plans
    .filter((p) => p.groupId === group.id && p.type === 'expense')
    .reduce((s, p) => s + p.amount * planOccurrences(p, monthStart, monthEnd).length, 0);
  const free = budget - spent - planned;
  const spentPct = Math.min(100, (spent / budget) * 100);
  const planPct = Math.min(100 - spentPct, (planned / budget) * 100);
  const byCat: Record<string, number> = {};
  for (const t of tx) byCat[t.categoryId] = (byCat[t.categoryId] ?? 0) + t.amount;
  const limits = Object.entries(group.budgets).slice(0, 4);
  const monthName = now.toLocaleDateString('ru-RU', { month: 'long' });

  return (
    <div className="card stack" style={{ gap: 14 }}>
      <div className="row-between">
        <h3>Бюджет на {monthName}</h3>
        <Link to={`/groups/${group.id}`} className="small">
          {group.name} →
        </Link>
      </div>
      <div className="row" style={{ gap: 18 }}>
        <div
          className="ring"
          role="img"
          aria-label={`Потрачено ${Math.round(spentPct)} процентов бюджета`}
          style={{
            background: `conic-gradient(var(--primary) 0 ${spentPct}%, var(--ring-plan) ${spentPct}% ${spentPct + planPct}%, var(--ring-track) ${spentPct + planPct}% 100%)`,
          }}
        >
          <div className="ring-hole">{Math.round(spentPct)}%</div>
        </div>
        <div className="stack" style={{ gap: 4 }}>
          <span>
            <b>{formatMoney(spent, group.currency)}</b> из {formatMoney(budget, group.currency)}
          </span>
          {planned > 0 && <span className="small muted">ещё {formatMoney(planned, group.currency)} по плану</span>}
          <span className={`bold ${free < 0 ? 'text-danger' : 'text-success'}`}>
            {free < 0 ? `превышение ${formatMoney(-free, group.currency)}` : `свободно ${formatMoney(free, group.currency)}`}
          </span>
        </div>
      </div>
      {limits.length > 0 && (
        <div className="row wrap" style={{ gap: 8 }}>
          {limits.map(([id, limit]) => {
            const used = Math.round(((byCat[id] ?? 0) / limit) * 100);
            return (
              <span key={id} className="chip" style={used >= 100 ? { background: 'var(--danger-soft)', color: 'var(--danger)' } : undefined}>
                {getCategory(id).name} {used}%
              </span>
            );
          })}
        </div>
      )}
    </div>
  );
}

function NoBudgetCard() {
  return (
    <div className="card stack" style={{ gap: 12 }}>
      <h3>Бюджет на месяц</h3>
      <p className="muted">Бюджет не задан. Задайте сумму на месяц и лимиты категорий в группе — здесь появится, сколько ещё можно потратить.</p>
      <Link to="/groups" className="small">
        Перейти к группам →
      </Link>
    </div>
  );
}
