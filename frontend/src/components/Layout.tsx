import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useApp } from '../context/AppContext';
import { Icon } from './Icon';
import { Avatar } from './ui';
import { MAX_GROUPS } from '../utils/constants';
import { useTheme } from '../hooks/useTheme';

export function Layout() {
  const { currentUser, myGroups, db, logout, loading, notice, dismissNotice } = useApp();
  // menuOpen — раскрытое меню на телефоне, userMenu — меню аватара
  const [menuOpen, setMenuOpen] = useState(false);
  const [userMenu, setUserMenu] = useState(false);
  const [theme, toggleTheme] = useTheme();
  const location = useLocation();
  const navigate = useNavigate();
  const userMenuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setMenuOpen(false);
    setUserMenu(false);
  }, [location.pathname]);

  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target as Node)) setUserMenu(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setMenuOpen(false);
        setUserMenu(false);
      }
    };
    document.addEventListener('mousedown', onClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onClick);
      document.removeEventListener('keydown', onKey);
    };
  }, []);

  // Всплывающее сообщение скрывается само через 5 секунд
  useEffect(() => {
    if (!notice) return;
    const t = window.setTimeout(dismissNotice, 5000);
    return () => window.clearTimeout(t);
  }, [notice, dismissNotice]);

  if (!currentUser) return null;

  const unread = db.notifications.filter((n) => n.userId === currentUser.id && !n.read).length;
  const reviewableGroupIds = myGroups
    .filter((g) => g.members.find((m) => m.userId === currentUser.id)?.role !== 'child')
    .map((g) => g.id);
  const pendingRequests = db.requests.filter((r) => r.status === 'pending' && reviewableGroupIds.includes(r.groupId)).length;
  const sharedCount = myGroups.filter((g) => g.type === 'shared' && !g.archived).length;

  // Основные разделы — в меню-«таблетке»; на телефоне то же меню раскрывается списком
  const mainLinks = (
    <>
      <NavLink to="/" end className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
        Главная
      </NavLink>
      <NavLink to="/groups" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
        Группы
      </NavLink>
      <NavLink to="/requests" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
        Запросы
        {pendingRequests > 0 && <span className="nav-badge">{pendingRequests}</span>}
      </NavLink>
      <NavLink to="/calendar" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
        Календарь
      </NavLink>
      <NavLink to="/analytics" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
        Аналитика
      </NavLink>
    </>
  );

  return (
    <div className="app">
      <header className="topbar">
        <Link to="/" className="logo">
          <span className="logo-mark">
            <Icon name="piggy" size={26} />
          </span>
          Копилка
        </Link>

        <nav className="topnav" aria-label="Разделы">
          {mainLinks}
        </nav>

        <div className="topbar-right">
          <button
            className="icon-btn burger"
            onClick={() => setMenuOpen((v) => !v)}
            aria-label="Меню"
            aria-expanded={menuOpen}
          >
            <Icon name={menuOpen ? 'x' : 'menu'} size={20} />
          </button>
          <button className="icon-btn" onClick={toggleTheme} aria-label={theme === 'light' ? 'Тёмная тема' : 'Светлая тема'} title="Сменить тему">
            <Icon name={theme === 'light' ? 'moon' : 'sun'} size={20} />
          </button>
          <button className="icon-btn" onClick={() => navigate('/notifications')} aria-label="Уведомления" title="Уведомления">
            <Icon name="bell" size={20} />
            {unread > 0 && <span style={{ position: 'absolute', top: 9, right: 10 }} className="notification-dot" />}
          </button>
          <div className="dropdown" ref={userMenuRef}>
            <button className="user-btn" onClick={() => setUserMenu((v) => !v)} aria-expanded={userMenu} aria-haspopup="menu">
              <span className="nowrap user-name">{currentUser.firstName}</span>
              <Avatar user={currentUser} size={44} />
            </button>
            {userMenu && (
              <div className="dropdown-menu" role="menu">
                <div style={{ padding: '8px 12px' }}>
                  <div className="bold">
                    {currentUser.firstName} {currentUser.lastName}
                  </div>
                  <div className="small muted">{currentUser.email}</div>
                </div>
                <div className="dropdown-sep" />
                <Link className="dropdown-item" to="/profile">
                  <Icon name="settings" /> Профиль и настройки
                </Link>
                <Link className="dropdown-item" to="/notifications">
                  <Icon name="bell" /> Уведомления
                  {unread > 0 && <span className="nav-badge" style={{ marginLeft: 'auto' }}>{unread}</span>}
                </Link>
                <Link className="dropdown-item" to="/currency">
                  <Icon name="exchange" /> Курсы валют
                </Link>
                <Link className="dropdown-item" to="/trips">
                  <Icon name="plane" /> Поездки
                  <span className="nav-badge nav-badge-soon" style={{ marginLeft: 'auto' }}>скоро</span>
                </Link>
                <Link className="dropdown-item" to="/help">
                  <Icon name="help" /> Помощь
                </Link>
                <div className="dropdown-sep" />
                <div className="small muted" style={{ padding: '4px 12px 8px' }}>
                  Общих групп: {sharedCount} из {MAX_GROUPS}
                </div>
                <button
                  className="dropdown-item"
                  onClick={async () => {
                    await logout();
                    navigate('/login');
                  }}
                >
                  <Icon name="logout" /> Выйти
                </button>
              </div>
            )}
          </div>
        </div>
      </header>

      <nav className={`mobile-menu ${menuOpen ? 'open' : ''}`} aria-label="Разделы">
        {mainLinks}
        <NavLink to="/currency" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
          Курсы валют
        </NavLink>
        <NavLink to="/profile" className={({ isActive }) => `topnav-link ${isActive ? 'active' : ''}`}>
          Профиль
        </NavLink>
      </nav>

      <div className="main">
        <main className="content">
          {loading ? (
            <div className="page-loader">
              <span className="spinner" /> Загружаем данные…
            </div>
          ) : (
            <Outlet />
          )}
        </main>
        {notice && (
          <div className={`toast toast-${notice.kind}`} role="alert" onClick={dismissNotice}>
            {notice.text}
          </div>
        )}
      </div>
    </div>
  );
}
