import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { ConfirmModal } from '../components/modals';
import { Avatar, Field, RoleBadge } from '../components/ui';
import { AVATAR_COLORS, COUNTRIES, CURRENCIES, getCountry } from '../utils/constants';
import { formatDate } from '../utils/format';
import { getRole } from '../utils/permissions';
import { Emo, Icon } from '../components/Icon';

type Tab = 'personal' | 'email' | 'password' | 'other';

export function ProfilePage() {
  const { currentUser } = useApp();
  const [tab, setTab] = useState<Tab>('personal');
  if (!currentUser) return null;

  const tabs: { id: Tab; label: string }[] = [
    { id: 'personal', label: 'Личные данные' },
    { id: 'email', label: 'Email' },
    { id: 'password', label: 'Пароль' },
    { id: 'other', label: 'Прочее' },
  ];

  return (
    <>
      <div className="page-header">
        <div className="row" style={{ gap: 16 }}>
          <Avatar user={currentUser} size={64} />
          <div>
            <h1>
              {currentUser.firstName} {currentUser.lastName}
            </h1>
            <p>
              {currentUser.email} · {getCountry(currentUser.country)?.flag} {getCountry(currentUser.country)?.name} · с нами с{' '}
              {formatDate(currentUser.createdAt)}
            </p>
          </div>
        </div>
      </div>

      <div className="tabs">
        {tabs.map((t) => (
          <button key={t.id} className={`tab ${tab === t.id ? 'active' : ''}`} onClick={() => setTab(t.id)}>
            {t.label}
          </button>
        ))}
      </div>

      <div className="grid grid-main">
        <div>
          {tab === 'personal' && <PersonalForm />}
          {tab === 'email' && <EmailForm />}
          {tab === 'password' && <PasswordForm />}
          {tab === 'other' && <OtherSettings />}
        </div>
        <MyGroupsCard />
      </div>
    </>
  );
}

function PersonalForm() {
  const { currentUser, updateProfile } = useApp();
  const [firstName, setFirstName] = useState(currentUser!.firstName);
  const [lastName, setLastName] = useState(currentUser!.lastName);
  const [country, setCountry] = useState(currentUser!.country);
  const [baseCurrency, setBaseCurrency] = useState(currentUser!.baseCurrency);
  const [avatarColor, setAvatarColor] = useState(currentUser!.avatarColor);
  const [saved, setSaved] = useState(false);

  const [error, setError] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!firstName.trim() || !lastName.trim()) return;
    const err = await updateProfile({ firstName: firstName.trim(), lastName: lastName.trim(), country, baseCurrency, avatarColor });
    setError(err);
    if (err) return;
    setSaved(true);
    setTimeout(() => setSaved(false), 2000);
  };

  return (
    <form className="card" onSubmit={submit}>
      <h2 style={{ marginBottom: 16 }}>Личные данные</h2>
      {saved && <div className="alert alert-success">Данные сохранены</div>}
      {error && <div className="alert alert-error">{error}</div>}
      <div className="form-row">
        <Field label="Имя">
          <input className="input" value={firstName} onChange={(e) => setFirstName(e.target.value)} required />
        </Field>
        <Field label="Фамилия">
          <input className="input" value={lastName} onChange={(e) => setLastName(e.target.value)} required />
        </Field>
      </div>
      <div className="form-row">
        <Field label="Страна">
          <select
            className="select"
            value={country}
            onChange={(e) => {
              setCountry(e.target.value);
              const cur = getCountry(e.target.value)?.currency;
              if (cur) setBaseCurrency(cur);
            }}
          >
            {COUNTRIES.map((c) => (
              <option key={c.code} value={c.code}>
                {c.flag} {c.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Основная валюта" hint="В ней показываются сводки на главной">
          <select className="select" value={baseCurrency} onChange={(e) => setBaseCurrency(e.target.value)}>
            {CURRENCIES.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </Field>
      </div>
      <Field label="Цвет аватара">
        <div className="row wrap">
          {AVATAR_COLORS.map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => setAvatarColor(c)}
              style={{
                width: 32,
                height: 32,
                borderRadius: '50%',
                background: c,
                border: c === avatarColor ? '3px solid var(--text)' : '3px solid transparent',
                cursor: 'pointer',
              }}
              aria-label={c}
            />
          ))}
        </div>
      </Field>
      <button className="btn">Сохранить</button>
    </form>
  );
}

function EmailForm() {
  const { currentUser, changeEmail } = useApp();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (email.trim().toLowerCase() === currentUser!.email) return setMsg({ ok: false, text: 'Это ваш текущий email' });
    const err = await changeEmail(email, password);
    if (err) return setMsg({ ok: false, text: err });
    setMsg({ ok: true, text: 'На новый адрес отправлено письмо. Email сменится, когда вы перейдёте по ссылке из него.' });
    setEmail('');
    setPassword('');
  };

  return (
    <form className="card" onSubmit={submit}>
      <h2>Смена email</h2>
      <p className="muted mt-8" style={{ marginBottom: 16 }}>
        Текущий адрес: <b>{currentUser!.email}</b>
      </p>
      {msg && <div className={`alert ${msg.ok ? 'alert-success' : 'alert-error'}`}>{msg.text}</div>}
      <Field label="Новый email">
        <input className="input" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
      </Field>
      <Field label="Текущий пароль" hint="Для подтверждения, что это вы">
        <input className="input" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
      </Field>
      <button className="btn">Изменить email</button>
    </form>
  );
}

function passwordStrength(p: string): { score: number; label: string } {
  let score = 0;
  if (p.length >= 8) score++;
  if (p.length >= 12) score++;
  if (/[A-ZА-Я]/.test(p) && /[a-zа-я]/.test(p)) score++;
  if (/\d/.test(p)) score++;
  if (/[^A-Za-zА-Яа-я0-9]/.test(p)) score++;
  const labels = ['Очень слабый', 'Слабый', 'Средний', 'Хороший', 'Надёжный', 'Отличный'];
  return { score, label: labels[score] };
}

function PasswordForm() {
  const { changePassword } = useApp();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const strength = passwordStrength(next);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (next.length < 8) return setMsg({ ok: false, text: 'Новый пароль должен быть не короче 8 символов' });
    if (next !== confirm) return setMsg({ ok: false, text: 'Пароли не совпадают' });
    if (next === current) return setMsg({ ok: false, text: 'Новый пароль совпадает с текущим' });
    const err = await changePassword(current, next);
    if (err) return setMsg({ ok: false, text: err });
    setMsg({ ok: true, text: 'Пароль успешно изменён' });
    setCurrent('');
    setNext('');
    setConfirm('');
  };

  return (
    <form className="card" onSubmit={submit}>
      <h2 style={{ marginBottom: 16 }}>Смена пароля</h2>
      {msg && <div className={`alert ${msg.ok ? 'alert-success' : 'alert-error'}`}>{msg.text}</div>}
      <Field label="Текущий пароль">
        <input className="input" type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} required />
      </Field>
      <Field label="Новый пароль">
        <input className="input" type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} required />
      </Field>
      {next && (
        <div style={{ marginTop: -6, marginBottom: 14 }}>
          <div className="progress">
            <div
              className="progress-bar"
              style={{
                width: `${(strength.score / 5) * 100}%`,
                background: strength.score < 2 ? 'var(--danger)' : strength.score < 4 ? 'var(--warning)' : 'var(--success)',
              }}
            />
          </div>
          <span className="small muted">{strength.label}</span>
        </div>
      )}
      <Field label="Повторите новый пароль" error={confirm && confirm !== next ? 'Пароли не совпадают' : null}>
        <input className="input" type="password" autoComplete="new-password" value={confirm} onChange={(e) => setConfirm(e.target.value)} required />
      </Field>
      <button className="btn">Изменить пароль</button>
    </form>
  );
}

function OtherSettings() {
  const { logout, deleteAccount } = useApp();
  const navigate = useNavigate();
  const [confirm, setConfirm] = useState<null | 'delete'>(null);
  const [error, setError] = useState<string | null>(null);
  return (
    <div className="stack">
      <div className="card">
        <h3>Выход</h3>
        <p className="muted mt-8">Завершить сеанс на этом устройстве.</p>
        <button
          className="btn btn-secondary mt-16"
          onClick={async () => {
            await logout();
            navigate('/login');
          }}
        >
          <Icon name="logout" size={16} /> Выйти
        </button>
      </div>
      <div className="card" style={{ borderColor: 'var(--danger)' }}>
        <h3 className="text-danger">Удаление аккаунта</h3>
        <p className="muted mt-8">
          Аккаунт удалится безвозвратно, вы выйдете из всех групп. Если вы лидер группы, сначала передайте лидерство или
          удалите группу.
        </p>
        {error && <div className="alert alert-error mt-16">{error}</div>}
        <button className="btn btn-danger mt-16" onClick={() => setConfirm('delete')}>
          Удалить аккаунт
        </button>
      </div>
      {confirm === 'delete' && (
        <ConfirmModal
          title="Удалить аккаунт?"
          text="Это действие нельзя отменить."
          confirmLabel="Удалить навсегда"
          danger
          onConfirm={async () => {
            const err = await deleteAccount();
            if (err) {
              setError(err);
              setConfirm(null);
            } else navigate('/login');
          }}
          onClose={() => setConfirm(null)}
        />
      )}
    </div>
  );
}

function MyGroupsCard() {
  const { myGroups, currentUser } = useApp();
  return (
    <div className="card" style={{ alignSelf: 'start' }}>
      <h3 style={{ marginBottom: 8 }}>Мои роли в группах</h3>
      {myGroups.length === 0 ? (
        <p className="small muted">Вы пока не состоите в группах.</p>
      ) : (
        <div className="list">
          {myGroups.map((g) => (
            <div className="list-item" key={g.id}>
              <span className="group-icon" style={{ width: 40, height: 40, borderRadius: 13 }}>
                <Emo e={g.icon} size={20} />
              </span>
              <div className="list-item-main list-item-title">{g.name}</div>
              <RoleBadge role={getRole(g, currentUser?.id)!} />
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
