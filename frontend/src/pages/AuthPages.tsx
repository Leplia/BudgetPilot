import { useEffect, useRef, useState, type FormEvent, type InputHTMLAttributes, type ReactNode } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { authApi } from '../api/backend';
import { errorMessage } from '../api/client';
import { DEMO_ACCOUNTS, DEMO_PASSWORD } from '../utils/demoAccounts';
import { COUNTRIES } from '../utils/constants';
import { Avatar, Field, RoleBadge } from '../components/ui';
import type { User } from '../types';
import { Icon } from '../components/Icon';
import { useTheme } from '../hooks/useTheme';

function AuthShell({ children }: { children: ReactNode }) {
  return (
    <div className="auth">
      <section className="auth-hero">
        <Link to="/login" className="logo">
          <span className="logo-mark">
            <Icon name="piggy" size={26} />
          </span>
          Копилка
        </Link>
        <div className="auth-pitch">
          <span className="auth-label">семейный бюджет</span>
          <h1>
            Копим
            <br />
            вместе,
            <br />
            <span className="auth-highlight">без споров</span>
          </h1>
          <p>Группы, планы платежей и запросы детей — всё на одной полке.</p>
        </div>
        {/* Декоративные «наклейки» с примерами того, что внутри */}
        <div className="auth-stickers" aria-hidden="true">
          <div className="sticker" style={{ left: 0, top: 20, transform: 'rotate(-4deg)' }}>
            <span className="sticker-icon" style={{ background: 'var(--primary)', color: 'var(--on-primary)' }}>
              <Icon name="users" size={18} />
            </span>
            <span>
              Семья и друзья
              <small>до 5 общих групп</small>
            </span>
          </div>
          <div className="sticker sticker-accent" style={{ left: 250, top: 0, transform: 'rotate(3deg)' }}>
            <Icon name="child" size={22} />
            <span>
              Мария просит кроссовки
              <small>родители решают</small>
            </span>
          </div>
          <div className="sticker sticker-soft" style={{ left: 60, top: 128, transform: 'rotate(2deg)' }}>
            <Icon name="calendar" size={22} />
            <span>
              Интернет · 6 число
              <small>планы и прогноз</small>
            </span>
          </div>
          <div className="sticker sticker-dark" style={{ left: 330, top: 118, transform: 'rotate(-2deg)' }}>
            <Icon name="chart" size={22} />
            <span>
              Норма сбережений
              <b>91%</b>
            </span>
          </div>
        </div>
      </section>
      <div className="auth-form">
        <ThemeDoodle />
        <div className="auth-box">{children}</div>
      </div>
    </div>
  );
}

/** Нарисованное «от руки» солнце (или луна в тёмной теме) — фоновая кнопка смены темы */
function ThemeDoodle() {
  const [theme, toggle] = useTheme();
  const dark = theme === 'dark';
  return (
    <button
      type="button"
      className="theme-doodle"
      onClick={toggle}
      aria-label={dark ? 'Включить светлую тему' : 'Включить тёмную тему'}
      title={dark ? 'Светлая тема' : 'Тёмная тема'}
    >
      <span className="theme-doodle-hint" aria-hidden="true">
        {dark ? 'тыкни на луну —' : 'тыкни на солнце —'}
        <br />
        {dark ? 'вернётся день' : 'наступит ночь'}
        <svg className="theme-doodle-arrow" width="46" height="30" viewBox="0 0 46 30" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
          <path d="M3 24 C 14 26, 30 20, 40 7" />
          <path d="M31 7 L 41 5 L 41 15" />
        </svg>
      </span>
      {dark ? (
        <svg className="theme-doodle-art" width="150" height="150" viewBox="0 0 150 150" fill="none" stroke="currentColor" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path className="doodle-fill" d="M88 30 C 62 30, 44 52, 46 78 C 48 104, 72 122, 98 116 C 80 110, 68 94, 68 74 C 68 54, 78 38, 88 30 Z" stroke="none" />
          <path d="M90 28 C 60 28, 40 52, 43 80 C 46 106, 72 124, 100 116 C 82 109, 69 93, 69 74 C 69 55, 78 39, 91 29" />
          <g className="doodle-stars" strokeWidth="4">
            <path d="M118 36 L 118 54 M109 45 L 127 45" />
            <path d="M126 86 L 126 98 M120 92 L 132 92" />
            <path d="M30 26 L 30 36 M25 31 L 35 31" />
            <circle cx="106" cy="70" r="1.5" />
            <circle cx="40" cy="124" r="1.5" />
          </g>
        </svg>
      ) : (
        <svg className="theme-doodle-art" width="150" height="150" viewBox="0 0 150 150" fill="none" stroke="currentColor" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <ellipse className="doodle-fill" cx="79" cy="73" rx="27" ry="25" stroke="none" />
          <path d="M76 46 C 93 43, 104 56, 102 72 C 100 89, 85 99, 70 96 C 55 93, 47 80, 50 66 C 53 53, 63 46, 79 45" />
          <g className="doodle-rays">
            <path d="M74 31 L 70 13" />
            <path d="M102 38 L 114 25" />
            <path d="M113 64 L 133 60" />
            <path d="M110 92 L 125 104" />
            <path d="M84 109 L 87 132" />
            <path d="M58 106 L 47 121" />
            <path d="M40 80 L 14 83" />
            <path d="M44 54 L 30 45" />
          </g>
        </svg>
      )}
    </button>
  );
}

/** Переключатель «Вход / Регистрация» над формой */
function AuthTabs({ active }: { active: 'login' | 'register' }) {
  return (
    <nav className="auth-tabs" aria-label="Вход или регистрация">
      <Link to="/login" className={active === 'login' ? 'active' : ''} aria-current={active === 'login' ? 'page' : undefined}>
        Вход
      </Link>
      <Link to="/register" className={active === 'register' ? 'active' : ''} aria-current={active === 'register' ? 'page' : undefined}>
        Регистрация
      </Link>
    </nav>
  );
}

/** Поле с иконкой слева; для пароля — кнопка «показать» справа */
function IconInput({
  icon,
  type = 'text',
  ...props
}: { icon: string } & InputHTMLAttributes<HTMLInputElement>) {
  const [shown, setShown] = useState(false);
  const isPassword = type === 'password';
  return (
    <div className="input-icon">
      <Icon name={icon} size={20} />
      <input {...props} type={isPassword && shown ? 'text' : type} />
      {isPassword && (
        <button type="button" className="input-eye" onClick={() => setShown((v) => !v)} aria-label={shown ? 'Скрыть пароль' : 'Показать пароль'}>
          <Icon name={shown ? 'eye-off' : 'eye'} size={20} />
        </button>
      )}
    </div>
  );
}

export function LoginPage() {
  const { login } = useApp();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const doLogin = async (e: string, p: string) => {
    setBusy(true);
    const err = await login(e, p);
    setBusy(false);
    if (err) setError(err);
    else navigate('/');
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    doLogin(email, password);
  };

  return (
    <AuthShell>
      <AuthTabs active="login" />
      <h2 className="auth-title">Привет снова!</h2>
      {error && <div className="alert alert-error">{error}</div>}
      <form onSubmit={submit}>
        <Field label="Email">
          <IconInput icon="mail" type="email" autoComplete="email" placeholder="you@example.com" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </Field>
        <div className="field">
          <div className="row-between">
            <label htmlFor="login-password">Пароль</label>
            <Link to="/forgot-password" className="small auth-link">
              Забыли?
            </Link>
          </div>
          <IconInput id="login-password" icon="lock" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </div>
        <button className="btn btn-block btn-lg" disabled={busy}>
          {busy ? 'Входим…' : 'Войти'} {!busy && <Icon name="arrowRight" size={20} />}
        </button>
      </form>

      <div className="mt-24">
        <p className="auth-caption">Демо-аккаунты · пароль {DEMO_PASSWORD}</p>
        <div className="stack" style={{ gap: 10 }}>
          {DEMO_ACCOUNTS.map((d) => {
            const u = { id: d.email, firstName: d.firstName, lastName: d.lastName, avatarColor: d.avatarColor } as User;
            return (
              <button key={d.email} type="button" className="demo-user" disabled={busy} onClick={() => doLogin(d.email, DEMO_PASSWORD)}>
                <Avatar user={u} size={38} />
                <div style={{ flex: 1 }}>
                  <div className="bold">
                    {d.firstName} {d.lastName}
                  </div>
                  <div className="small muted">{d.note}</div>
                </div>
                <RoleBadge role={d.role} />
              </button>
            );
          })}
        </div>
      </div>
    </AuthShell>
  );
}

export function RegisterPage() {
  const { register } = useApp();
  const navigate = useNavigate();
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', country: 'RU', password: '', confirm: '' });
  const [error, setError] = useState<string | null>(null);
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (form.password.length < 8) return setError('Пароль должен быть не короче 8 символов');
    if (form.password !== form.confirm) return setError('Пароли не совпадают');
    setBusy(true);
    const { confirm: _confirm, ...input } = form;
    const err = await register(input);
    setBusy(false);
    if (err) return setError(err);
    navigate('/onboarding');
  };

  return (
    <AuthShell>
      <AuthTabs active="register" />
      <h2 className="auth-title">Новый аккаунт</h2>
      {error && <div className="alert alert-error">{error}</div>}
      <form onSubmit={submit}>
        <div className="form-row">
          <Field label="Имя">
            <IconInput icon="user" autoComplete="given-name" value={form.firstName} onChange={set('firstName')} required />
          </Field>
          <Field label="Фамилия">
            <IconInput icon="user" autoComplete="family-name" value={form.lastName} onChange={set('lastName')} required />
          </Field>
        </div>
        <Field label="Email">
          <IconInput icon="mail" type="email" autoComplete="email" placeholder="you@example.com" value={form.email} onChange={set('email')} required />
        </Field>
        <Field label="Страна" hint="Определяет основную валюту — её можно поменять в профиле">
          <select className="select" value={form.country} onChange={set('country')}>
            {COUNTRIES.map((c) => (
              <option key={c.code} value={c.code}>
                {c.flag} {c.name}
              </option>
            ))}
          </select>
        </Field>
        <div className="form-row">
          <Field label="Пароль">
            <IconInput icon="lock" type="password" autoComplete="new-password" placeholder="от 8 символов" value={form.password} onChange={set('password')} required />
          </Field>
          <Field label="Ещё раз">
            <IconInput icon="lock" type="password" autoComplete="new-password" value={form.confirm} onChange={set('confirm')} required />
          </Field>
        </div>
        <button className="btn btn-accent btn-block btn-lg" disabled={busy}>
          {busy ? 'Создаём…' : 'Создать аккаунт'} {!busy && <Icon name="arrowRight" size={20} />}
        </button>
      </form>
      <p className="text-center bold mt-16">
        Уже с нами? <Link to="/login">Войти</Link>
      </p>
    </AuthShell>
  );
}

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      await authApi.forgotPassword(email);
      setSent(true);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthShell>
      <h1>Восстановление пароля</h1>
      <p className="muted mt-8" style={{ marginBottom: 24 }}>
        Мы отправим ссылку для сброса пароля на вашу почту.
      </p>
      {error && <div className="alert alert-error">{error}</div>}
      {sent ? (
        <div className="alert alert-success">
          Если аккаунт с адресом {email} существует, письмо уже в пути. Пока почта не подключена, ссылка пишется в лог authservice.
        </div>
      ) : (
        <form onSubmit={submit}>
          <Field label="Email">
            <input className="input" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
          </Field>
          <button className="btn btn-block" disabled={busy}>
            Отправить ссылку
          </button>
        </form>
      )}
      <p className="mt-16">
        <Link to="/login">← Вернуться ко входу</Link>
      </p>
    </AuthShell>
  );
}

/** Ссылка из письма: /reset-password?token=... */
export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string | null>(token ? null : 'В ссылке нет токена. Запросите письмо ещё раз.');
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (password.length < 8) return setError('Пароль должен быть не короче 8 символов');
    if (password !== confirm) return setError('Пароли не совпадают');
    setBusy(true);
    try {
      await authApi.resetPassword(token, password);
      setDone(true);
      setError(null);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthShell>
      <h1>Новый пароль</h1>
      <p className="muted mt-8" style={{ marginBottom: 24 }}>
        После смены пароля все сеансы на других устройствах завершатся.
      </p>
      {error && <div className="alert alert-error">{error}</div>}
      {done ? (
        <div className="alert alert-success">
          Пароль изменён. <Link to="/login">Войти с новым паролем</Link>
        </div>
      ) : (
        <form onSubmit={submit}>
          <Field label="Новый пароль">
            <input className="input" type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
          </Field>
          <Field label="Повторите пароль">
            <input className="input" type="password" autoComplete="new-password" value={confirm} onChange={(e) => setConfirm(e.target.value)} required />
          </Field>
          <button className="btn btn-block" disabled={busy || !token}>
            Сохранить пароль
          </button>
        </form>
      )}
      <p className="mt-16">
        <Link to="/login">← Вернуться ко входу</Link>
      </p>
    </AuthShell>
  );
}

/** Ссылка из письма: /verify-email?token=... (после регистрации или смены email) */
export function VerifyEmailPage() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const { currentUser, reload } = useApp();
  const [state, setState] = useState<'loading' | 'ok' | 'error'>(token ? 'loading' : 'error');
  const [error, setError] = useState(token ? '' : 'В ссылке нет токена');
  const sent = useRef(false);

  useEffect(() => {
    if (!token || sent.current) return;
    sent.current = true; // токен одноразовый: не отправляем повторно в StrictMode
    authApi
      .verifyEmail(token)
      .then(() => {
        setState('ok');
        reload().catch(() => undefined);
      })
      .catch((e) => {
        setError(errorMessage(e));
        setState('error');
      });
  }, [token, reload]);

  return (
    <AuthShell>
      <h1>Подтверждение email</h1>
      <div className="mt-16">
        {state === 'loading' && <p className="muted">Проверяем ссылку…</p>}
        {state === 'ok' && <div className="alert alert-success">Email подтверждён</div>}
        {state === 'error' && <div className="alert alert-error">{error}</div>}
      </div>
      <p className="mt-16">
        {currentUser ? <Link to="/profile">Перейти в профиль</Link> : <Link to="/login">Войти</Link>}
      </p>
    </AuthShell>
  );
}
