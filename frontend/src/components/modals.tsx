import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import type { Goal, Group, Plan, PlanRepeat, RequestPriority, TransactionType } from '../types';
import { useApp } from '../context/AppContext';
import { CATEGORIES, CURRENCIES, GROUP_ICONS } from '../utils/constants';
import { formatMoney } from '../utils/format';
import { REPEAT_LABELS, todayIso } from '../utils/calendar';
import { Field, Modal, Segmented } from './ui';
import { Emo } from './Icon';

// Местная дата: toISOString() дал бы вчерашний день после полуночи по UTC+3
const today = todayIso;

/* ============ Добавление дохода / расхода ============ */
export function TransactionModal({
  group: initialGroup,
  groups,
  onClose,
  initialType = 'expense',
}: {
  group: Group;
  /** Если передан список из нескольких групп, в окне появляется выбор группы */
  groups?: Group[];
  onClose: () => void;
  initialType?: TransactionType;
}) {
  const { addTransaction } = useApp();
  const [groupId, setGroupId] = useState(initialGroup.id);
  const group = groups?.find((g) => g.id === groupId) ?? initialGroup;
  // В группе без доходов записываются только траты
  const [type, setType] = useState<TransactionType>(group.hasIncome ? initialType : 'expense');
  const [amount, setAmount] = useState('');
  const [categoryId, setCategoryId] = useState(type === 'income' ? 'salary' : 'food');
  const [description, setDescription] = useState('');
  const [date, setDate] = useState(today());
  const [error, setError] = useState<string | null>(null);

  const cats = CATEGORIES.filter((c) => c.type === type);

  const [saving, setSaving] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(amount.replace(',', '.'));
    if (!value || value <= 0) return setError('Введите сумму больше нуля');
    setSaving(true);
    // Сегодняшняя дата — текущий момент, прошлые — полдень этого дня (чтобы не уехать на соседний день по UTC)
    const when = date === today() ? new Date() : new Date(`${date}T12:00:00`);
    const err = await addTransaction({ groupId: group.id, type, amount: value, categoryId, description: description.trim(), date: when.toISOString() });
    setSaving(false);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title={group.hasIncome ? 'Новая операция' : 'Новая трата'} onClose={onClose}>
      <form onSubmit={submit}>
        {groups && groups.length > 1 && (
          <Field label="Группа">
            <select
              className="select"
              value={groupId}
              onChange={(e) => {
                const g = groups.find((x) => x.id === e.target.value);
                setGroupId(e.target.value);
                if (g && !g.hasIncome) {
                  setType('expense');
                  setCategoryId('food');
                }
              }}
            >
              {groups.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        {group.hasIncome && (
        <div className="mb-16" style={{ marginBottom: 16 }}>
          <Segmented<TransactionType>
            value={type}
            onChange={(t) => {
              setType(t);
              setCategoryId(t === 'income' ? 'salary' : 'food');
            }}
            options={[
              { value: 'expense', label: '− Расход' },
              { value: 'income', label: '+ Доход' },
            ]}
          />
        </div>
        )}
        <Field label={`Сумма, ${group.currency}`} error={error}>
          <input className="input" inputMode="decimal" autoFocus value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="0" />
        </Field>
        <Field label="Категория">
          <div className="chip-picker" role="radiogroup" aria-label="Категория">
            {cats.map((c) => (
              <button
                key={c.id}
                type="button"
                role="radio"
                aria-checked={c.id === categoryId}
                className={c.id === categoryId ? 'active' : ''}
                onClick={() => setCategoryId(c.id)}
              >
                <Emo e={c.icon} size={16} /> {c.name}
              </button>
            ))}
          </div>
        </Field>
        <Field label="Описание">
          <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Например: продукты на неделю" />
        </Field>
        <Field label="Дата">
          <input className="input" type="date" value={date} max={today()} onChange={(e) => setDate(e.target.value)} />
        </Field>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn btn-success" disabled={saving}>{saving ? 'Сохраняем…' : 'Записать'}</button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ Запрос на покупку (для ребёнка) ============ */
export function RequestModal({ groups, defaultGroupId, onClose }: { groups: Group[]; defaultGroupId?: string; onClose: () => void }) {
  const { createRequest } = useApp();
  const [groupId, setGroupId] = useState(defaultGroupId ?? groups[0]?.id ?? '');
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [categoryId, setCategoryId] = useState('other');
  const [priority, setPriority] = useState<RequestPriority>('medium');
  const [comment, setComment] = useState('');
  const [link, setLink] = useState('');
  const [error, setError] = useState<string | null>(null);
  const group = groups.find((g) => g.id === groupId);

  const [saving, setSaving] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(amount.replace(',', '.'));
    if (!title.trim()) return setError('Напишите, что хотите купить');
    if (!value || value <= 0) return setError('Укажите примерную стоимость');
    setSaving(true);
    const err = await createRequest({ groupId, title: title.trim(), amount: value, categoryId, priority, comment: comment.trim(), link: link.trim() || undefined });
    setSaving(false);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title="Запрос на покупку" onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        {groups.length > 1 && (
          <Field label="Группа">
            <select className="select" value={groupId} onChange={(e) => setGroupId(e.target.value)}>
              {groups.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        <Field label="Что хочу купить">
          <input className="input" autoFocus value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Например: наушники" />
        </Field>
        <div className="form-row">
          <Field label={`Стоимость, ${group?.currency ?? ''}`}>
            <input className="input" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="0" />
          </Field>
          <Field label="Категория">
            <select className="select" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              {CATEGORIES.filter((c) => c.type === 'expense').map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <Field label="Насколько важно">
          <Segmented<RequestPriority>
            value={priority}
            onChange={setPriority}
            options={[
              { value: 'low', label: 'Можно подождать' },
              { value: 'medium', label: 'Важно' },
              { value: 'high', label: 'Срочно' },
            ]}
          />
        </Field>
        <Field label="Зачем это нужно">
          <textarea className="textarea" value={comment} onChange={(e) => setComment(e.target.value)} placeholder="Объясните родителям, почему это важно" />
        </Field>
        <Field label="Ссылка на товар (необязательно)">
          <input className="input" type="url" value={link} onChange={(e) => setLink(e.target.value)} placeholder="https://" />
        </Field>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn" disabled={saving}>{saving ? 'Отправляем…' : 'Отправить запрос'}</button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ Создание группы ============ */
export function CreateGroupModal({ onClose }: { onClose: () => void }) {
  const { createGroup, currentUser } = useApp();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [icon, setIcon] = useState(GROUP_ICONS[0]);
  const [currency, setCurrency] = useState(currentUser?.baseCurrency ?? 'RUB');
  const [hasIncome, setHasIncome] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return setError('Введите название группы');
    const res = await createGroup({ name: name.trim(), description: description.trim(), icon, currency, hasIncome });
    if (typeof res === 'string') return setError(res);
    onClose();
    navigate(`/groups/${res.id}`);
  };

  return (
    <Modal title="Новая финансовая группа" onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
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
          <input className="input" autoFocus value={name} onChange={(e) => setName(e.target.value)} placeholder="Например: Семья" />
        </Field>
        <Field label="Описание">
          <input className="input" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Для чего эта группа" />
        </Field>
        <Field label="Валюта бюджета" hint="Все операции группы ведутся в этой валюте">
          <select className="select" value={currency} onChange={(e) => setCurrency(e.target.value)}>
            {CURRENCIES.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </Field>
        <IncomeCheckbox checked={hasIncome} onChange={setHasIncome} />
        <div className="alert alert-info">Вы станете лидером группы и сможете пригласить участников по коду.</div>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn">Создать</button>
        </div>
      </form>
    </Modal>
  );
}

/** Галочка «В группе есть доходы»: без доходов группа только считает траты (поездка, ремонт, подарок) */
export function IncomeCheckbox({ checked, onChange }: { checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <label className="check-row">
      <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      <span>
        <b>В группе есть доходы</b>
        <span className="small muted">
          {checked
            ? 'Записываются доходы и расходы, считается баланс.'
            : 'Только траты: статистика покажет, сколько потрачено, баланс не уходит в минус.'}
        </span>
      </span>
    </label>
  );
}

/* ============ Вступление по коду ============ */
export function JoinGroupModal({ onClose }: { onClose: () => void }) {
  const { joinGroup } = useApp();
  const navigate = useNavigate();
  const [code, setCode] = useState('');
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const res = await joinGroup(code);
    if (typeof res === 'string') return setError(res);
    onClose();
    navigate(`/groups/${res.id}`);
  };

  return (
    <Modal title="Вступить в группу" onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        <Field label="Код приглашения" hint="Попросите код у лидера группы: он есть на вкладке «Участники»">
          <input
            className="input"
            autoFocus
            value={code}
            onChange={(e) => setCode(e.target.value.toUpperCase())}
            placeholder="ABC123"
            style={{ letterSpacing: '0.15em', fontWeight: 600 }}
          />
        </Field>
        <p className="small muted" style={{ marginBottom: 14 }}>
          После вступления вы получите роль «Ребёнок». Лидер группы может изменить вашу роль.
        </p>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn" disabled={code.length < 4}>
            Вступить
          </button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ План: будущий доход или расход ============ */
export function PlanModal({
  groups,
  plan,
  defaultGroupId,
  defaultDate,
  onClose,
}: {
  groups: Group[];
  plan?: Plan;
  defaultGroupId?: string;
  defaultDate?: string;
  onClose: () => void;
}) {
  const { createPlan, updatePlan } = useApp();
  const [groupId, setGroupId] = useState(plan?.groupId ?? defaultGroupId ?? groups[0]?.id ?? '');
  const group = groups.find((g) => g.id === groupId);
  const [type, setType] = useState<TransactionType>(plan?.type ?? 'expense');
  const [title, setTitle] = useState(plan?.title ?? '');
  const [amount, setAmount] = useState(plan ? String(plan.amount) : '');
  const [categoryId, setCategoryId] = useState(plan?.categoryId ?? 'home');
  const [date, setDate] = useState(plan?.nextDate ?? defaultDate ?? today());
  const [repeat, setRepeat] = useState<PlanRepeat>(plan?.repeat ?? 'monthly');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const incomeAllowed = group?.hasIncome ?? true;
  const effectiveType = incomeAllowed ? type : 'expense';
  const cats = CATEGORIES.filter((c) => c.type === effectiveType);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(amount.replace(',', '.'));
    if (!title.trim()) return setError('Назовите план: например, «Коммуналка»');
    if (!value || value <= 0) return setError('Введите сумму больше нуля');
    if (!date) return setError('Выберите дату');
    const category = cats.some((c) => c.id === categoryId) ? categoryId : cats[0].id;
    setSaving(true);
    const err = plan
      ? await updatePlan(plan.id, { title: title.trim(), amount: value, categoryId: category, date, repeat })
      : await createPlan(groupId, { title: title.trim(), type: effectiveType, amount: value, categoryId: category, date, repeat });
    setSaving(false);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title={plan ? 'Изменить план' : 'Новый план'} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        {!plan && groups.length > 1 && (
          <Field label="Группа">
            <select className="select" value={groupId} onChange={(e) => setGroupId(e.target.value)}>
              {groups.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        {!plan && incomeAllowed && (
          <div style={{ marginBottom: 16 }}>
            <Segmented<TransactionType>
              value={type}
              onChange={(t) => {
                setType(t);
                setCategoryId(t === 'income' ? 'salary' : 'home');
              }}
              options={[
                { value: 'expense', label: '− Расход' },
                { value: 'income', label: '+ Доход' },
              ]}
            />
          </div>
        )}
        <Field label="Название">
          <input className="input" autoFocus value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Например: коммуналка" />
        </Field>
        <div className="form-row">
          <Field label={`Сумма, ${group?.currency ?? ''}`}>
            <input className="input" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="0" />
          </Field>
          <Field label="Категория">
            <select className="select" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              {cats.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <div className="form-row">
          <Field label={plan ? 'Ближайшая дата' : 'Дата'}>
            <input className="input" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
          </Field>
          <Field label="Повтор">
            <select className="select" value={repeat} onChange={(e) => setRepeat(e.target.value as PlanRepeat)}>
              {(Object.keys(REPEAT_LABELS) as PlanRepeat[]).map((r) => (
                <option key={r} value={r}>
                  {REPEAT_LABELS[r]}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <p className="small muted" style={{ marginBottom: 14 }}>
          План — это напоминание: операция запишется, когда вы нажмёте «Выполнено» в календаре или на вкладке «Планы».
        </p>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn" disabled={saving}>{saving ? 'Сохраняем…' : 'Сохранить'}</button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ Выполнить план: записать операцию ============ */
export function CompletePlanModal({ plan, group, onClose }: { plan: Plan; group: Group; onClose: () => void }) {
  const { completePlan } = useApp();
  const [amount, setAmount] = useState(String(plan.amount));
  const [date, setDate] = useState(plan.nextDate < today() ? plan.nextDate : today());
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(amount.replace(',', '.'));
    if (!value || value <= 0) return setError('Введите сумму больше нуля');
    setSaving(true);
    const when = date === today() ? new Date() : new Date(`${date}T12:00:00`);
    const err = await completePlan(plan.id, { amount: value, date: when.toISOString() });
    setSaving(false);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title={`Выполнено: ${plan.title}`} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        <p className="small muted" style={{ marginBottom: 14 }}>
          Запишем {plan.type === 'income' ? 'доход' : 'расход'} в группу «{group.name}»
          {plan.repeat !== 'none' ? ' и перенесём план на следующий период.' : '. Разовый план после этого закроется.'}
        </p>
        <div className="form-row">
          <Field label={`Фактическая сумма, ${group.currency}`}>
            <input className="input" inputMode="decimal" autoFocus value={amount} onChange={(e) => setAmount(e.target.value)} />
          </Field>
          <Field label="Дата операции">
            <input className="input" type="date" value={date} max={today()} onChange={(e) => setDate(e.target.value)} />
          </Field>
        </div>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn" disabled={saving}>{saving ? 'Записываем…' : 'Записать'}</button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ Цель накоплений ============ */
const GOAL_ICONS = ['🎯', '🏖️', '💻', '🚗', '🏠', '🎁', '📱', '🛞', '🎓', '💍'];

export function GoalModal({ group, goal, onClose }: { group: Group; goal?: Goal; onClose: () => void }) {
  const { createGoal, updateGoal } = useApp();
  const [icon, setIcon] = useState(goal?.icon ?? GOAL_ICONS[0]);
  const [title, setTitle] = useState(goal?.title ?? '');
  const [target, setTarget] = useState(goal ? String(goal.targetAmount) : '');
  const [deadline, setDeadline] = useState(goal?.deadline ?? '');
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(target.replace(',', '.'));
    if (!title.trim()) return setError('Напишите, на что копите');
    if (!value || value <= 0) return setError('Укажите сумму цели');
    const data = { title: title.trim(), icon, targetAmount: value, deadline: deadline || null };
    const err = goal ? await updateGoal(group.id, goal.id, data) : await createGoal(group.id, data);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title={goal ? 'Изменить цель' : 'Новая цель'} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        <Field label="Иконка">
          <div className="icon-picker">
            {GOAL_ICONS.map((i) => (
              <button type="button" key={i} className={i === icon ? 'active' : ''} onClick={() => setIcon(i)} aria-label="Иконка">
                <Emo e={i} size={20} />
              </button>
            ))}
          </div>
        </Field>
        <Field label="На что копим">
          <input className="input" autoFocus value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Например: отпуск на море" />
        </Field>
        <div className="form-row">
          <Field label={`Сумма цели, ${group.currency}`}>
            <input className="input" inputMode="decimal" value={target} onChange={(e) => setTarget(e.target.value)} placeholder="0" />
          </Field>
          <Field label="Срок (необязательно)">
            <input className="input" type="date" value={deadline} min={today()} onChange={(e) => setDeadline(e.target.value)} />
          </Field>
        </div>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn">Сохранить</button>
        </div>
      </form>
    </Modal>
  );
}

/** Положить деньги в копилку цели или забрать их */
export function GoalDepositModal({ group, goal, onClose }: { group: Group; goal: Goal; onClose: () => void }) {
  const { depositGoal } = useApp();
  const [mode, setMode] = useState<'in' | 'out'>('in');
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);
  const left = Math.max(0, goal.targetAmount - goal.savedAmount);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const value = Number(amount.replace(',', '.'));
    if (!value || value <= 0) return setError('Введите сумму больше нуля');
    const err = await depositGoal(group.id, goal.id, mode === 'in' ? value : -value);
    if (err) return setError(err);
    onClose();
  };

  return (
    <Modal title={goal.title} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <div className="alert alert-error">{error}</div>}
        <div style={{ marginBottom: 16 }}>
          <Segmented
            value={mode}
            onChange={setMode}
            options={[
              { value: 'in', label: '+ Отложить' },
              { value: 'out', label: '− Забрать' },
            ]}
          />
        </div>
        <p className="small muted" style={{ marginBottom: 14 }}>
          Накоплено {formatMoney(goal.savedAmount, group.currency)} из {formatMoney(goal.targetAmount, group.currency)}
          {left > 0 ? ` — осталось ${formatMoney(left, group.currency)}` : ' — цель достигнута'}
        </p>
        <Field label={`Сумма, ${group.currency}`}>
          <input className="input" inputMode="decimal" autoFocus value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="0" />
        </Field>
        <div className="row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button className="btn">{mode === 'in' ? 'Отложить' : 'Забрать'}</button>
        </div>
      </form>
    </Modal>
  );
}

/* ============ Подтверждение ============ */
export function ConfirmModal({
  title,
  text,
  confirmLabel = 'Подтвердить',
  danger,
  onConfirm,
  onClose,
}: {
  title: string;
  text: string;
  confirmLabel?: string;
  danger?: boolean;
  onConfirm: () => void;
  onClose: () => void;
}) {
  return (
    <Modal
      title={title}
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-secondary" onClick={onClose}>
            Отмена
          </button>
          <button
            className={`btn ${danger ? 'btn-danger' : ''}`}
            onClick={() => {
              onConfirm();
              onClose();
            }}
          >
            {confirmLabel}
          </button>
        </>
      }
    >
      <p>{text}</p>
    </Modal>
  );
}
