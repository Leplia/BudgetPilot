import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { CreateGroupModal, JoinGroupModal } from '../components/modals';
import { AvatarStack, EmptyState, RoleBadge } from '../components/ui';
import { MAX_GROUPS, ROLE_DESCRIPTIONS, ROLE_LABELS } from '../utils/constants';
import { formatMoney, isSameMonth } from '../utils/format';
import { getRole } from '../utils/permissions';
import { balanceOf, totalExpenses } from '../utils/stats';
import type { Role } from '../types';
import { Emo, Icon } from '../components/Icon';

export function GroupsPage() {
  const { myGroups, db, currentUser, getUser } = useApp();
  const [modal, setModal] = useState<null | 'create' | 'join'>(null);
  // В лимит 5 групп входят только общие активные группы: личный счёт и архив не считаются
  const active = myGroups.filter((g) => !g.archived);
  const archived = myGroups.filter((g) => g.archived);
  const sharedCount = active.filter((g) => g.type === 'shared').length;
  const limitReached = sharedCount >= MAX_GROUPS;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Мои группы</h1>
          <p>
            Личный счёт и {sharedCount} из {MAX_GROUPS} общих групп
          </p>
        </div>
        <div className="row">
          <button className="btn btn-secondary" disabled={limitReached} onClick={() => setModal('join')}>
            <Icon name="key" size={16} /> Вступить по коду
          </button>
          <button className="btn" disabled={limitReached} onClick={() => setModal('create')}>
            + Создать группу
          </button>
        </div>
      </div>

      {limitReached && <div className="alert alert-warning">Достигнут лимит в {MAX_GROUPS} общих групп. Чтобы создать новую, покиньте одну из текущих или перенесите её в архив.</div>}

      {active.length === 0 ? (
        <div className="card">
          <EmptyState icon="👨‍👩‍👧" title="Групп пока нет" text="Создайте первую группу — для семьи, друзей или личных накоплений." />
        </div>
      ) : (
        <div className="grid grid-3">
          {active.map((g) => {
            const role = getRole(g, currentUser?.id)!;
            const tx = db.transactions.filter((t) => t.groupId === g.id);
            const monthExpense = tx.filter((t) => t.type === 'expense' && isSameMonth(t.date)).reduce((s, t) => s + t.amount, 0);
            const pending = db.requests.filter((r) => r.groupId === g.id && r.status === 'pending').length;
            return (
              <Link key={g.id} to={`/groups/${g.id}`} className="card card-link">
                <div className="row">
                  <div className="group-icon">
                    <Emo e={g.icon} size={24} />
                  </div>
                  <div className="list-item-main">
                    <h3 className="list-item-title">{g.name}</h3>
                    <div className="small muted list-item-title">{g.description || 'Без описания'}</div>
                  </div>
                </div>
                <div className="row wrap mt-16">
                  {g.type === 'personal' ? <span className="badge badge-info">Личный</span> : <RoleBadge role={role} />}
                  {!g.hasIncome && <span className="badge badge-neutral">Только траты</span>}
                  <span className="badge badge-neutral">{g.currency}</span>
                  {pending > 0 && role !== 'child' && <span className="badge badge-pending">{pending} запрос(а)</span>}
                </div>
                <div className="grid grid-2 mt-16" style={{ gap: 8 }}>
                  <div>
                    <div className="small muted">{g.hasIncome ? 'Баланс' : 'Потрачено всего'}</div>
                    <div className="bold">{formatMoney(g.hasIncome ? balanceOf(tx) : totalExpenses(tx), g.currency)}</div>
                  </div>
                  <div>
                    <div className="small muted">Расходы за месяц</div>
                    <div className="bold">{formatMoney(monthExpense, g.currency)}</div>
                  </div>
                </div>
                <div className="row-between mt-16">
                  {g.type === 'personal' ? (
                    <span className="small muted">Видите только вы</span>
                  ) : (
                    <>
                      <AvatarStack users={g.members.map((m) => getUser(m.userId))} />
                      <span className="small muted">{g.members.length} участн.</span>
                    </>
                  )}
                </div>
              </Link>
            );
          })}
          {Array.from({ length: Math.max(0, MAX_GROUPS - sharedCount) }).map((_, i) => (
            <button
              key={i}
              className="card"
              style={{ borderStyle: 'dashed', boxShadow: 'none', cursor: 'pointer', font: 'inherit', color: 'var(--text-3)', minHeight: 160 }}
              onClick={() => setModal('create')}
            >
              + Свободный слот
            </button>
          ))}
        </div>
      )}

      {archived.length > 0 && (
        <div className="mt-24">
          <h2 className="row"><Icon name="archive" /> Архив</h2>
          <div className="grid grid-3 mt-16">
            {archived.map((g) => (
              <Link key={g.id} to={`/groups/${g.id}`} className="card card-link" style={{ opacity: 0.75 }}>
                <div className="row">
                  <div className="group-icon">
                    <Emo e={g.icon} size={24} />
                  </div>
                  <div className="list-item-main">
                    <h3 className="list-item-title">{g.name}</h3>
                    <div className="small muted">
                      {g.hasIncome ? 'Баланс' : 'Потрачено'}{' '}
                      {formatMoney(
                        g.hasIncome
                          ? balanceOf(db.transactions.filter((t) => t.groupId === g.id))
                          : totalExpenses(db.transactions.filter((t) => t.groupId === g.id)),
                        g.currency,
                      )}
                    </div>
                  </div>
                </div>
              </Link>
            ))}
          </div>
        </div>
      )}

      <div className="card mt-24">
        <h3>Роли в группе</h3>
        <div className="grid grid-3 mt-16">
          {(Object.keys(ROLE_LABELS) as Role[]).map((r) => (
            <div key={r}>
              <RoleBadge role={r} />
              <p className="small muted mt-8">{ROLE_DESCRIPTIONS[r]}</p>
            </div>
          ))}
        </div>
      </div>

      {modal === 'create' && <CreateGroupModal onClose={() => setModal(null)} />}
      {modal === 'join' && <JoinGroupModal onClose={() => setModal(null)} />}
    </>
  );
}
