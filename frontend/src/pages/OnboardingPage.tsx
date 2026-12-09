import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { CreateGroupModal, JoinGroupModal } from '../components/modals';
import { Icon } from '../components/Icon';

/** Первый экран после регистрации: личный счёт уже есть, можно создать группу или вступить в существующую */
export function OnboardingPage() {
  const { currentUser, myGroups } = useApp();
  const [modal, setModal] = useState<null | 'create' | 'join'>(null);
  const personal = myGroups.find((g) => g.type === 'personal');

  return (
    <div style={{ maxWidth: 900, margin: '40px auto' }}>
      <h1>Добро пожаловать, {currentUser?.firstName}!</h1>
      <p className="muted mt-8">
        Мы уже создали вам <b>личный счёт</b> — там видны только ваши доходы и расходы. Для общего бюджета создайте группу
        или присоединитесь к существующей.
      </p>
      <div className="grid grid-3 mt-24">
        <Link to={personal ? `/groups/${personal.id}` : '/groups'} className="card card-link" style={{ color: 'inherit' }}>
          <div className="group-icon"><Icon name="user" size={26} /></div>
          <h2 className="mt-8">Личный счёт</h2>
          <p className="muted mt-8">Записывайте свои траты, планируйте платежи и копите на цели.</p>
        </Link>
        <button className="card card-link" style={{ textAlign: 'left', cursor: 'pointer', font: 'inherit' }} onClick={() => setModal('create')}>
          <div className="group-icon"><Icon name="home" size={26} /></div>
          <h2 className="mt-8">Создать группу</h2>
          <p className="muted mt-8">Вы станете лидером: приглашайте семью, назначайте роли и задавайте бюджет.</p>
        </button>
        <button className="card card-link" style={{ textAlign: 'left', cursor: 'pointer', font: 'inherit' }} onClick={() => setModal('join')}>
          <div className="group-icon"><Icon name="key" size={26} /></div>
          <h2 className="mt-8">У меня есть код</h2>
          <p className="muted mt-8">Вступите в группу, которую уже создал кто-то из близких.</p>
        </button>
      </div>
      <p className="mt-24 text-right">
        <Link to="/">Пропустить →</Link>
      </p>
      {modal === 'create' && <CreateGroupModal onClose={() => setModal(null)} />}
      {modal === 'join' && <JoinGroupModal onClose={() => setModal(null)} />}
    </div>
  );
}
