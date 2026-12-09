import { useState } from 'react';
import { useApp } from '../context/AppContext';
import { RequestModal } from '../components/modals';
import { RequestCard } from '../components/RequestCard';
import { EmptyState, Segmented } from '../components/ui';
import { getRole, permissions } from '../utils/permissions';
import type { RequestStatus } from '../types';

/** Все запросы на покупку по всем группам пользователя */
export function RequestsPage() {
  const { db, myGroups, currentUser } = useApp();
  const [status, setStatus] = useState<'all' | RequestStatus>('pending');
  const [groupId, setGroupId] = useState('');
  const [open, setOpen] = useState(false);
  if (!currentUser) return null;

  const childGroups = myGroups.filter((g) => getRole(g, currentUser.id) === 'child');
  const visible = db.requests.filter((r) => {
    const g = myGroups.find((x) => x.id === r.groupId);
    if (!g) return false;
    const role = getRole(g, currentUser.id);
    // Дети видят только свои запросы, взрослые — все запросы группы
    return role && (permissions.reviewRequests(role) || r.authorId === currentUser.id);
  });
  const list = visible
    .filter((r) => status === 'all' || r.status === status)
    .filter((r) => !groupId || r.groupId === groupId)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  const count = (s: RequestStatus) => visible.filter((r) => r.status === s).length;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Запросы на покупку</h1>
          <p>{childGroups.length ? 'Попросите родителей о покупке и следите за решением' : 'Рассматривайте запросы детей из всех ваших групп'}</p>
        </div>
        {childGroups.length > 0 && (
          <button className="btn" onClick={() => setOpen(true)}>
            + Новый запрос
          </button>
        )}
      </div>

      <div className="row wrap" style={{ marginBottom: 16 }}>
        <Segmented
          value={status}
          onChange={setStatus}
          options={[
            { value: 'pending', label: `Ожидают (${count('pending')})` },
            { value: 'approved', label: `Одобрены (${count('approved')})` },
            { value: 'rejected', label: `Отклонены (${count('rejected')})` },
            { value: 'all', label: 'Все' },
          ]}
        />
        {myGroups.length > 1 && (
          <select className="select" style={{ width: 220 }} value={groupId} onChange={(e) => setGroupId(e.target.value)}>
            <option value="">Все группы</option>
            {myGroups.map((g) => (
              <option key={g.id} value={g.id}>
                {g.name}
              </option>
            ))}
          </select>
        )}
      </div>

      {list.length === 0 ? (
        <div className="card">
          <EmptyState icon="🛍️" title="Запросов нет" text="Когда появятся новые запросы, они будут здесь." />
        </div>
      ) : (
        <div className="grid grid-2">
          {list.map((r) => (
            <RequestCard key={r.id} request={r} showGroup />
          ))}
        </div>
      )}

      {open && <RequestModal groups={childGroups} onClose={() => setOpen(false)} />}
    </>
  );
}
