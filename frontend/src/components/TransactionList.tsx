import type { Transaction } from '../types';
import { useApp } from '../context/AppContext';
import { getCategory } from '../utils/constants';
import { formatDate, formatMoney } from '../utils/format';
import { EmptyState } from './ui';
import { CatIcon, Icon } from './Icon';

interface Props {
  transactions: Transaction[];
  currencyOf: (t: Transaction) => string;
  showGroup?: boolean;
  onDelete?: (id: string) => void;
}

export function TransactionList({ transactions, currencyOf, showGroup, onDelete }: Props) {
  const { getUser, db } = useApp();

  if (transactions.length === 0) {
    return <EmptyState icon="🧾" title="Операций пока нет" text="Здесь появятся доходы и расходы." />;
  }

  return (
    <div className="list">
      {transactions.map((t) => {
        const cat = getCategory(t.categoryId);
        const author = getUser(t.authorId);
        const group = showGroup ? db.groups.find((g) => g.id === t.groupId) : undefined;
        return (
          <div className="list-item" key={t.id}>
            <CatIcon cat={cat} className="cat-icon" />
            <div className="list-item-main">
              <div className="list-item-title">
                {t.description || cat.name}
                {t.requestId && (
                  <span className="badge badge-primary" style={{ marginLeft: 6 }}>
                    по запросу
                  </span>
                )}
              </div>
              <div className="list-item-sub">
                {cat.name} · {formatDate(t.date)} · {author?.firstName ?? '—'}
                {group && ` · ${group.name}`}
              </div>
            </div>
            <div className={`bold nowrap ${t.type === 'income' ? 'text-success' : ''}`}>
              {formatMoney(t.type === 'income' ? t.amount : -t.amount, currencyOf(t), { sign: true })}
            </div>
            {onDelete && (
              <button className="icon-action" title="Удалить" aria-label="Удалить операцию" onClick={() => onDelete(t.id)}>
                <Icon name="trash" size={18} />
              </button>
            )}
          </div>
        );
      })}
    </div>
  );
}
