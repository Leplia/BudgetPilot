import { useState } from 'react';
import type { Group, Plan } from '../types';
import { useApp } from '../context/AppContext';
import { getCategory } from '../utils/constants';
import { formatDay, REPEAT_LABELS, todayIso } from '../utils/calendar';
import { formatMoney } from '../utils/format';
import { getRole, permissions } from '../utils/permissions';
import { CompletePlanModal, ConfirmModal, PlanModal } from './modals';
import { CatIcon, Icon } from './Icon';

/** Список планов с действиями «Выполнено», «Пропустить», «Изменить», «Удалить» (для взрослых участников). */
export function PlanList({ plans, showGroup = false, date }: { plans: Plan[]; showGroup?: boolean; date?: string }) {
  const { db, currentUser, skipPlan, deletePlan, updatePlan } = useApp();
  const [completing, setCompleting] = useState<Plan | null>(null);
  const [editing, setEditing] = useState<Plan | null>(null);
  const [deleting, setDeleting] = useState<Plan | null>(null);
  const today = todayIso();

  if (plans.length === 0) return null;
  const groupOf = (p: Plan) => db.groups.find((g) => g.id === p.groupId);

  return (
    <div className="plan-list">
      {plans.map((p) => {
        const group = groupOf(p);
        const cat = getCategory(p.categoryId);
        const role = getRole(group, currentUser?.id);
        const canManage = !!group && !!role && permissions.managePlans(role) && !group.archived;
        // В календаре будущие повторы показываются как прогноз: отметить можно только ближайший платёж
        const isNext = !date || date === p.nextDate;
        const overdue = p.active && p.nextDate < today;
        return (
          <div className={`plan-item ${!p.active ? 'plan-paused' : ''}`} key={`${p.id}-${date ?? ''}`}>
            <CatIcon cat={cat} className="plan-icon" />
            <div className="plan-main">
              <div className="plan-title">{p.title}</div>
              <div className="small muted">
                {showGroup && group ? `${group.name} · ` : ''}
                {isNext ? formatDay(p.nextDate) : formatDay(date!)} · {REPEAT_LABELS[p.repeat].toLowerCase()}
                {!p.active && ' · на паузе'}
                {overdue && isNext && <span className="text-danger bold"> · просрочено</span>}
              </div>
            </div>
            <div className={`plan-amount ${p.type === 'income' ? 'text-success' : ''}`}>
              {formatMoney(p.type === 'income' ? p.amount : -p.amount, group?.currency ?? '', { sign: p.type === 'income' })}
            </div>
            {canManage && (
              <div className="plan-actions">
                {p.active && isNext && (
                  <>
                    <button className="icon-action icon-action-primary" title="Записать операцию" aria-label="Отметить как выполненный" onClick={() => setCompleting(p)}>
                      <Icon name="check" size={18} />
                    </button>
                    <button className="icon-action" title="Пропустить этот платёж" aria-label="Пропустить этот платёж" onClick={() => skipPlan(p.id)}>
                      <Icon name="skip" size={18} />
                    </button>
                  </>
                )}
                {p.repeat !== 'none' && (
                  <button
                    className="icon-action"
                    title={p.active ? 'Поставить на паузу' : 'Возобновить'}
                    aria-label={p.active ? 'Поставить на паузу' : 'Возобновить'}
                    onClick={() => updatePlan(p.id, { active: !p.active })}
                  >
                    <Icon name={p.active ? 'pause' : 'play'} size={18} />
                  </button>
                )}
                <button className="icon-action" title="Изменить" aria-label="Изменить план" onClick={() => setEditing(p)}>
                  <Icon name="edit" size={18} />
                </button>
                <button className="icon-action" title="Удалить" aria-label="Удалить план" onClick={() => setDeleting(p)}>
                  <Icon name="trash" size={18} />
                </button>
              </div>
            )}
          </div>
        );
      })}
      {completing && groupOf(completing) && (
        <CompletePlanModal plan={completing} group={groupOf(completing) as Group} onClose={() => setCompleting(null)} />
      )}
      {editing && <PlanModal groups={db.groups} plan={editing} onClose={() => setEditing(null)} />}
      {deleting && (
        <ConfirmModal
          title="Удалить план?"
          text={`«${deleting.title}» больше не будет появляться в календаре. Записанные операции останутся.`}
          confirmLabel="Удалить"
          danger
          onConfirm={() => deletePlan(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </div>
  );
}
