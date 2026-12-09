import { Link, useNavigate } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { EmptyState, RoleBadge } from '../components/ui';
import { MAX_GROUPS, ROLE_DESCRIPTIONS } from '../utils/constants';
import { formatRelative } from '../utils/format';
import { Icon } from '../components/Icon';

export function NotificationsPage() {
  const { db, currentUser, markNotificationRead, markAllNotificationsRead } = useApp();
  const navigate = useNavigate();
  const list = db.notifications
    .filter((n) => n.userId === currentUser?.id)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  const unread = list.filter((n) => !n.read).length;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Уведомления</h1>
          <p>{unread ? `Непрочитанных: ${unread}` : 'Все уведомления прочитаны'}</p>
        </div>
        {unread > 0 && (
          <button className="btn btn-secondary" onClick={markAllNotificationsRead}>
            <Icon name="check" size={16} /> Прочитать все
          </button>
        )}
      </div>
      <div className="card">
        {list.length === 0 ? (
          <EmptyState icon="🔔" title="Уведомлений нет" text="Здесь появятся запросы, решения и приглашения." />
        ) : (
          <div className="list">
            {list.map((n) => (
              <button
                key={n.id}
                className="list-item"
                style={{ background: 'none', border: 0, borderBottom: '1px solid var(--border)', font: 'inherit', color: 'inherit', textAlign: 'left', cursor: 'pointer', width: '100%' }}
                onClick={() => {
                  markNotificationRead(n.id);
                  if (n.link) navigate(n.link);
                }}
              >
                {!n.read ? <span className="notification-dot" /> : <span style={{ width: 8 }} />}
                <div className="list-item-main">
                  <div style={{ fontWeight: n.read ? 400 : 600 }}>{n.text}</div>
                  <div className="list-item-sub">{formatRelative(n.createdAt)}</div>
                </div>
                {n.link && <span className="muted">›</span>}
              </button>
            ))}
          </div>
        )}
      </div>
    </>
  );
}

const FAQ: { q: string; a: string }[] = [
  { q: 'Что такое личный счёт?', a: 'Он создаётся автоматически при регистрации. В нём видны только ваши доходы и расходы: участников и приглашений нет, удалить его нельзя.' },
  { q: 'Сколько групп можно создать?', a: `Можно состоять максимум в ${MAX_GROUPS} общих группах — созданных вами или тех, куда вас пригласили. Личный счёт и группы в архиве в этот лимит не входят.` },
  { q: 'Что значит «В группе есть доходы»?', a: 'Галочка при создании группы. Если её снять, группа только считает траты (поездка, ремонт, подарок): доходы записать нельзя, а вместо баланса в минусе статистика показывает, сколько потрачено.' },
  { q: 'Как запланировать платёж?', a: 'В группе нажмите «Запланировать» или откройте вкладку «Планы». План бывает разовым, еженедельным или ежемесячным. Когда платёж прошёл, нажмите кнопку с галочкой — операция запишется, а план перейдёт на следующий период. Все планы видны в «Календаре».' },
  { q: 'Как задать бюджет на месяц?', a: 'На вкладке «Обзор» нажмите «Настроить» у лимитов: там общий бюджет группы и лимиты по категориям. Обзор показывает, сколько осталось с учётом запланированных трат.' },
  { q: 'Зачем архив?', a: 'Закончилась поездка — перенесите группу в архив в настройках. История сохранится, изменения станут недоступны, и группа освободит место в лимите.' },
  { q: 'Как пригласить члена семьи?', a: 'Откройте группу → вкладка «Участники» и отправьте код приглашения. Новый участник получает роль «Ребёнок», лидер может её повысить.' },
  { q: 'Как работают запросы на покупку?', a: 'Ребёнок создаёт запрос с суммой и комментарием. Лидер или родитель одобряет или отклоняет его. Одобренный запрос автоматически записывается в расходы группы.' },
  { q: 'Когда появятся поездки?', a: 'Планирование путешествий выделяется в отдельный сервис travelservice и пока в разработке. Сейчас поездку можно вести как группу без доходов.' },
  { q: 'Откуда берутся курсы валют?', a: 'Курсы загружаются из открытого источника open.er-api.com и обновляются раз в сутки. Без интернета используются примерные курсы.' },
  { q: 'Как передать роль лидера?', a: 'Во вкладке «Участники» выберите для нужного человека роль «Лидер». Вы автоматически станете родителем.' },
];

export function HelpPage() {
  return (
    <>
      <div className="page-header">
        <div>
          <h1>Помощь</h1>
          <p>Как устроена Копилка</p>
        </div>
      </div>
      <div className="grid grid-3">
        {(['leader', 'parent', 'child'] as const).map((r) => (
          <div className="card" key={r}>
            <RoleBadge role={r} />
            <p className="mt-8">{ROLE_DESCRIPTIONS[r]}</p>
          </div>
        ))}
      </div>
      <div className="card mt-16">
        <h2 style={{ marginBottom: 8 }}>Частые вопросы</h2>
        {FAQ.map((f) => (
          <details key={f.q} style={{ borderBottom: '1px solid var(--border)', padding: '12px 0' }}>
            <summary className="bold" style={{ cursor: 'pointer' }}>
              {f.q}
            </summary>
            <p className="muted mt-8">{f.a}</p>
          </details>
        ))}
      </div>
    </>
  );
}

export function NotFoundPage() {
  return (
    <div className="card" style={{ maxWidth: 520, margin: '60px auto' }}>
      <EmptyState
        icon="🧭"
        title="Страница не найдена"
        text="Возможно, она была удалена или вы перешли по неверной ссылке."
        action={
          <Link to="/" className="btn">
            На главную
          </Link>
        }
      />
    </div>
  );
}
