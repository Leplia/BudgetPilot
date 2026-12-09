import { useState } from 'react';
import type { PurchaseRequest } from '../types';
import { useApp } from '../context/AppContext';
import { getCategory } from '../utils/constants';
import { formatMoney, formatRelative } from '../utils/format';
import { getRole, permissions } from '../utils/permissions';
import { Avatar, Modal, StatusBadge } from './ui';
import { CatIcon, Icon } from './Icon';

const PRIORITY: Record<PurchaseRequest['priority'], { label: string; cls: string }> = {
  low: { label: 'Можно подождать', cls: 'badge-neutral' },
  medium: { label: 'Важно', cls: 'badge-primary' },
  high: { label: 'Срочно', cls: 'badge-rejected' },
};

export function RequestCard({ request, showGroup }: { request: PurchaseRequest; showGroup?: boolean }) {
  const { db, currentUser, getUser, reviewRequest, cancelRequest } = useApp();
  const [review, setReview] = useState<null | 'approve' | 'reject'>(null);
  const [comment, setComment] = useState('');

  const group = db.groups.find((g) => g.id === request.groupId);
  const role = getRole(group, currentUser?.id);
  const author = getUser(request.authorId);
  const reviewer = request.reviewedBy ? getUser(request.reviewedBy) : undefined;
  const cat = getCategory(request.categoryId);
  const canReview = role && permissions.reviewRequests(role) && request.status === 'pending';
  const isMine = request.authorId === currentUser?.id;
  const currency = group?.currency ?? 'RUB';

  return (
    <div className="card">
      <div className="row" style={{ alignItems: 'flex-start' }}>
        <CatIcon cat={cat} className="cat-icon" />
        <div className="list-item-main">
          <div className="row-between wrap" style={{ alignItems: 'flex-start' }}>
            <div>
              <h3>{request.title}</h3>
              <div className="small muted">
                {cat.name}
                {showGroup && group && ` · ${group.name}`}
              </div>
            </div>
            <div className="text-right">
              <div className="bold" style={{ fontSize: 18 }}>
                {formatMoney(request.amount, currency)}
              </div>
              <StatusBadge status={request.status} />
            </div>
          </div>

          {request.comment && <p className="mt-8">{request.comment}</p>}
          {request.link && (
            <a href={request.link} target="_blank" rel="noreferrer" className="small">
              <Icon name="link" size={16} /> Ссылка на товар
            </a>
          )}

          <div className="row wrap mt-8 small muted">
            <Avatar user={author} size={22} />
            <span>{author?.firstName}</span>
            <span>· {formatRelative(request.createdAt)}</span>
            <span className={`badge ${PRIORITY[request.priority].cls}`}>{PRIORITY[request.priority].label}</span>
          </div>

          {request.status !== 'pending' && reviewer && (
            <div className={`alert ${request.status === 'approved' ? 'alert-success' : 'alert-error'} mt-8`} style={{ marginBottom: 0 }}>
              <b>{reviewer.firstName}:</b> {request.reviewComment || (request.status === 'approved' ? 'Одобрено' : 'Отклонено')}
            </div>
          )}

          {(canReview || (isMine && request.status === 'pending')) && (
            <div className="row mt-16">
              {canReview && (
                <>
                  <button className="btn btn-success btn-sm" onClick={() => setReview('approve')}>
                    <Icon name="check" size={16} /> Одобрить
                  </button>
                  <button className="btn btn-secondary btn-sm" onClick={() => setReview('reject')}>
                    <Icon name="x" size={16} /> Отклонить
                  </button>
                </>
              )}
              {isMine && request.status === 'pending' && (
                <button className="btn btn-ghost btn-sm" onClick={() => cancelRequest(request.id)}>
                  Отменить запрос
                </button>
              )}
            </div>
          )}
        </div>
      </div>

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
          {review === 'approve' && (
            <div className="alert alert-info">Сумма будет автоматически записана в расходы группы.</div>
          )}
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
