import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import type { AppNotification, Database, Goal, Group, Plan, PurchaseRequest, Role, Transaction, User } from '../types';
import { authApi, groupApi, toGroup, toUser, txApi, usersFromGroups, type ApiGroup, type ApiUser, type AuthResponse } from '../api/backend';
import { errorMessage, lastRefreshUser, refreshTokens, session } from '../api/client';
import { todayIso } from '../utils/calendar';

/**
 * Глобальное состояние приложения поверх API gateway.
 *
 * С сервера: пользователь (authservice), группы, участники и цели (groupservice),
 * операции, планы и запросы на покупку (transactionservice).
 * Уведомления собираются из запросов, планов и участников групп, в localStorage хранится только «прочитано».
 */

const READ_KEY = 'kopilka.notifications.read';
const POLL_INTERVAL = 30_000;

type Result = string | null; // null — успех, строка — текст ошибки

export interface RegisterInput {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  country: string;
}

export interface Notice {
  id: number;
  kind: 'error' | 'success';
  text: string;
}

interface AppContextValue {
  db: Database;
  /** Идёт восстановление сессии при открытии приложения */
  booting: boolean;
  /** Данные загружаются с сервера в первый раз после входа */
  loading: boolean;
  currentUser: User | null;
  myGroups: Group[];
  getUser: (id: string) => User | undefined;
  reload: () => Promise<void>;
  notice: Notice | null;
  notify: (text: string, kind?: Notice['kind']) => void;
  dismissNotice: () => void;

  login: (email: string, password: string) => Promise<Result>;
  register: (input: RegisterInput) => Promise<Result>;
  logout: () => Promise<void>;

  updateProfile: (patch: Partial<Pick<User, 'firstName' | 'lastName' | 'country' | 'baseCurrency' | 'avatarColor'>>) => Promise<Result>;
  changeEmail: (newEmail: string, password: string) => Promise<Result>;
  changePassword: (current: string, next: string) => Promise<Result>;
  deleteAccount: () => Promise<Result>;

  createGroup: (input: Pick<Group, 'name' | 'description' | 'icon' | 'currency' | 'hasIncome'>) => Promise<Group | string>;
  joinGroup: (code: string) => Promise<Group | string>;
  updateGroup: (
    id: string,
    patch: Partial<Pick<Group, 'name' | 'description' | 'icon' | 'currency' | 'hasIncome'>>,
  ) => Promise<Result>;
  deleteGroup: (id: string) => Promise<Result>;
  leaveGroup: (id: string) => Promise<Result>;
  setMemberRole: (groupId: string, userId: string, role: Role) => Promise<Result>;
  setMemberLimit: (groupId: string, userId: string, limit: number | undefined) => Promise<Result>;
  removeMember: (groupId: string, userId: string) => Promise<Result>;
  regenerateInvite: (groupId: string) => Promise<Result>;
  setBudgets: (groupId: string, budgets: Record<string, number>) => Promise<Result>;
  setMonthlyBudget: (groupId: string, amount: number | null) => Promise<Result>;
  setArchived: (groupId: string, archived: boolean) => Promise<Result>;

  createGoal: (groupId: string, goal: Pick<Goal, 'title' | 'icon' | 'targetAmount' | 'deadline'>) => Promise<Result>;
  updateGoal: (groupId: string, goalId: string, patch: Partial<Pick<Goal, 'title' | 'icon' | 'targetAmount' | 'deadline'>>) => Promise<Result>;
  depositGoal: (groupId: string, goalId: string, amount: number) => Promise<Result>;
  deleteGoal: (groupId: string, goalId: string) => Promise<Result>;

  addTransaction: (t: Omit<Transaction, 'id' | 'authorId'>) => Promise<Result>;
  deleteTransaction: (id: string) => Promise<Result>;

  createRequest: (r: Pick<PurchaseRequest, 'groupId' | 'title' | 'amount' | 'categoryId' | 'comment' | 'link' | 'priority'>) => Promise<Result>;
  reviewRequest: (id: string, approve: boolean, comment: string) => Promise<Result>;
  cancelRequest: (id: string) => Promise<Result>;

  createPlan: (
    groupId: string,
    p: Pick<Plan, 'title' | 'type' | 'amount' | 'categoryId' | 'repeat'> & { date: string },
  ) => Promise<Result>;
  updatePlan: (
    id: string,
    patch: Partial<Pick<Plan, 'title' | 'amount' | 'categoryId' | 'repeat' | 'active'>> & { date?: string },
  ) => Promise<Result>;
  /** Записать операцию по плану (сумма и дата — по желанию) и сдвинуть план */
  completePlan: (id: string, body?: { amount?: number; date?: string }) => Promise<Result>;
  skipPlan: (id: string) => Promise<Result>;
  deletePlan: (id: string) => Promise<Result>;

  markNotificationRead: (id: string) => void;
  markAllNotificationsRead: () => void;
}

const AppContext = createContext<AppContextValue | null>(null);

function loadJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (raw) return JSON.parse(raw) as T;
  } catch {
    /* ignore */
  }
  return fallback;
}

function saveJson(key: string, value: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* ignore */
  }
}

interface ServerData {
  groups: ApiGroup[];
  transactions: Transaction[];
  requests: PurchaseRequest[];
  plans: Plan[];
}

const EMPTY: ServerData = { groups: [], transactions: [], requests: [], plans: [] };

/** Уведомления из данных: новые запросы для взрослых, решения по своим запросам, новые участники для лидера. */
function deriveNotifications(me: User, data: ServerData, users: Map<string, User>, read: Set<string>): AppNotification[] {
  const name = (id: string) => users.get(id)?.firstName || 'Участник';
  const roleIn = (groupId: string) =>
    data.groups.find((g) => g.id === groupId)?.members.find((m) => m.userId === me.id)?.role;
  const list: AppNotification[] = [];

  for (const r of data.requests) {
    if (r.status === 'pending' && r.authorId !== me.id && roleIn(r.groupId) && roleIn(r.groupId) !== 'child') {
      list.push({
        id: `req-${r.id}`,
        userId: me.id,
        text: `${name(r.authorId)} отправил(а) запрос: «${r.title}»`,
        link: `/groups/${r.groupId}?tab=requests`,
        createdAt: r.createdAt,
        read: false,
      });
    }
    if (r.authorId === me.id && r.status !== 'pending') {
      list.push({
        id: `rev-${r.id}`,
        userId: me.id,
        text: `Ваш запрос «${r.title}» ${r.status === 'approved' ? 'одобрен' : 'отклонён'}${r.reviewComment ? `: ${r.reviewComment}` : ''}`,
        link: '/requests',
        createdAt: r.reviewedAt ?? r.createdAt,
        read: false,
      });
    }
  }

  // Платежи по плану на сегодня и просроченные — взрослым, которые могут их отметить
  const today = todayIso();
  for (const p of data.plans) {
    if (!p.active || p.nextDate > today) continue;
    const role = roleIn(p.groupId);
    if (!role || role === 'child') continue;
    const group = data.groups.find((g) => g.id === p.groupId);
    list.push({
      id: `plan-${p.id}-${p.nextDate}`,
      userId: me.id,
      text: `${p.nextDate === today ? 'Сегодня' : 'Просрочено'} по плану: «${p.title}»${group ? ` в группе «${group.name}»` : ''}`,
      link: '/calendar',
      createdAt: `${p.nextDate}T00:00:00Z`,
      read: false,
    });
  }

  const monthAgo = Date.now() - 30 * 24 * 3600 * 1000;
  for (const g of data.groups) {
    if (g.myRole !== 'leader') continue;
    for (const m of g.members) {
      if (m.userId === me.id || new Date(m.joinedAt).getTime() < monthAgo) continue;
      list.push({
        id: `join-${g.id}-${m.userId}`,
        userId: me.id,
        text: `${name(m.userId)} присоединился(-ась) к группе «${g.name}»`,
        link: `/groups/${g.id}?tab=members`,
        createdAt: m.joinedAt,
        read: false,
      });
    }
  }

  return list
    .map((n) => ({ ...n, read: read.has(n.id) }))
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [currentUser, setCurrentUser] = useState<User | null>(null);
  const [booting, setBooting] = useState(true);
  const [loading, setLoading] = useState(false);
  const [data, setData] = useState<ServerData>(EMPTY);
  const [readIds, setReadIds] = useState<Record<string, string[]>>(() => loadJson(READ_KEY, {}));
  const [notice, setNotice] = useState<Notice | null>(null);
  const userRef = useRef<User | null>(null);
  userRef.current = currentUser;

  useEffect(() => saveJson(READ_KEY, readIds), [readIds]);

  const notify = useCallback((text: string, kind: Notice['kind'] = 'error') => {
    setNotice({ id: Date.now(), kind, text });
  }, []);

  /** Загружает с сервера группы, операции, планы и запросы. */
  const reload = useCallback(async () => {
    if (!userRef.current) return;
    const groups = await groupApi.myGroups();
    const [txLists, requests, plans] = await Promise.all([
      Promise.all(groups.map((g) => txApi.allTransactions(g.id))),
      txApi.myRequests(),
      txApi.myPlans(),
    ]);
    setData({ groups, transactions: txLists.flat(), requests, plans });
  }, []);

  const resetState = useCallback(() => {
    session.clear();
    setCurrentUser(null);
    setData(EMPTY);
  }, []);

  const startSession = useCallback(
    async (user: User) => {
      userRef.current = user;
      setCurrentUser(user);
      setLoading(true);
      try {
        await reload();
      } catch (e) {
        notify(errorMessage(e));
      } finally {
        setLoading(false);
      }
    },
    [reload, notify],
  );

  // Восстановление сессии по refresh-токену при открытии приложения
  useEffect(() => {
    session.onExpired(() => {
      resetState();
      notify('Сессия истекла, войдите снова');
    });
    (async () => {
      if (session.hasRefreshToken() && (await refreshTokens())) {
        const user = lastRefreshUser ? toUser(lastRefreshUser as ApiUser) : await authApi.me();
        await startSession(user);
      }
      setBooting(false);
    })().catch(() => setBooting(false));
    return () => session.onExpired(null);
  }, [resetState, notify, startSession]);

  // Обновляем данные раз в 30 секунд и при возвращении на вкладку: так видны действия других участников
  useEffect(() => {
    if (!currentUser) return;
    const tick = () => {
      if (document.visibilityState === 'visible') reload().catch(() => undefined);
    };
    const timer = window.setInterval(tick, POLL_INTERVAL);
    window.addEventListener('focus', tick);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener('focus', tick);
    };
  }, [currentUser, reload]);

  /**
   * Выполняет запрос к API, затем перезагружает данные.
   * toast — показать ошибку всплывающим сообщением (для кнопок без своей формы).
   */
  const run = useCallback(
    async (action: () => Promise<unknown>, toast = true): Promise<Result> => {
      try {
        await action();
      } catch (e) {
        const msg = errorMessage(e);
        if (toast) notify(msg);
        return msg;
      }
      try {
        await reload();
      } catch (e) {
        notify(errorMessage(e));
      }
      return null;
    },
    [reload, notify],
  );

  const authenticate = async (call: () => Promise<AuthResponse>): Promise<Result> => {
    try {
      const res = await call();
      session.set(res);
      await startSession(toUser(res.user));
      return null;
    } catch (e) {
      return errorMessage(e);
    }
  };

  // ---------- производные данные ----------
  const groups = useMemo(() => data.groups.map(toGroup), [data.groups]);
  const users = useMemo(() => {
    const map = new Map<string, User>();
    for (const u of usersFromGroups(data.groups)) map.set(u.id, u);
    if (currentUser) map.set(currentUser.id, currentUser);
    return map;
  }, [data.groups, currentUser]);

  const me = currentUser?.id ?? '';
  const notifications = useMemo(
    () => (currentUser ? deriveNotifications(currentUser, data, users, new Set(readIds[currentUser.id] ?? [])) : []),
    [currentUser, data, users, readIds],
  );

  const db: Database = useMemo(
    () => ({
      users: [...users.values()],
      groups,
      transactions: data.transactions,
      requests: data.requests,
      plans: data.plans,
      notifications,
    }),
    [users, groups, data.transactions, data.requests, data.plans, notifications],
  );

  const markRead = (ids: string[]) =>
    setReadIds((s) => ({ ...s, [me]: [...new Set([...(s[me] ?? []), ...ids])] }));

  const groupResult = async (call: () => Promise<ApiGroup>): Promise<Group | string> => {
    try {
      const g = await call();
      await reload();
      return toGroup(g);
    } catch (e) {
      return errorMessage(e);
    }
  };

  const value: AppContextValue = {
    db,
    booting,
    loading,
    currentUser,
    myGroups: groups,
    getUser: (id) => users.get(id),
    reload,
    notice,
    notify,
    dismissNotice: () => setNotice(null),

    // ---------- Авторизация ----------
    login: (email, password) => authenticate(() => authApi.login(email, password)),
    register: (input) => authenticate(() => authApi.register(input)),
    async logout() {
      try {
        await authApi.logout();
      } catch {
        /* всё равно выходим */
      }
      resetState();
    },

    // ---------- Профиль ----------
    async updateProfile(patch) {
      try {
        setCurrentUser(await authApi.updateMe(patch));
        return null;
      } catch (e) {
        return errorMessage(e);
      }
    },
    changeEmail: (newEmail, password) => run(() => authApi.changeEmail(newEmail, password), false),
    async changePassword(current, next) {
      try {
        await authApi.changePassword(current, next);
        // Сервер отзывает все сессии — входим заново с новым паролем, чтобы не выкинуло через 15 минут
        if (currentUser) {
          const res = await authApi.login(currentUser.email, next);
          session.set(res);
        }
        return null;
      } catch (e) {
        return errorMessage(e);
      }
    },
    async deleteAccount() {
      try {
        await authApi.deleteMe();
        resetState();
        return null;
      } catch (e) {
        return errorMessage(e);
      }
    },

    // ---------- Группы ----------
    createGroup: (input) => groupResult(() => groupApi.create(input)),
    joinGroup: (code) => groupResult(() => groupApi.join(code)),
    updateGroup: (id, patch) => run(() => groupApi.update(id, patch)),
    deleteGroup: (id) => run(() => groupApi.remove(id)),
    leaveGroup: (id) => run(() => groupApi.leave(id), false),
    setMemberRole: (groupId, userId, role) => run(() => groupApi.updateMember(groupId, userId, { role })),
    setMemberLimit: (groupId, userId, limit) =>
      run(() => groupApi.updateMember(groupId, userId, { monthlyLimit: limit ?? null })),
    removeMember: (groupId, userId) => run(() => groupApi.removeMember(groupId, userId)),
    regenerateInvite: (groupId) => run(() => groupApi.regenerateInvite(groupId)),
    setBudgets: (groupId, budgets) => run(() => groupApi.setBudgets(groupId, budgets)),
    setMonthlyBudget: (groupId, amount) => run(() => groupApi.setMonthlyBudget(groupId, amount), false),
    setArchived: (groupId, archived) => run(() => (archived ? groupApi.archive(groupId) : groupApi.unarchive(groupId))),

    // ---------- Цели накоплений ----------
    createGoal: (groupId, goal) => run(() => groupApi.createGoal(groupId, goal), false),
    updateGoal: (groupId, goalId, patch) =>
      run(() => groupApi.updateGoal(groupId, goalId, { ...patch, clearDeadline: patch.deadline === null || undefined }), false),
    depositGoal: (groupId, goalId, amount) => run(() => groupApi.depositGoal(groupId, goalId, amount), false),
    deleteGoal: (groupId, goalId) => run(() => groupApi.deleteGoal(groupId, goalId)),

    // ---------- Операции ----------
    addTransaction: (t) =>
      run(
        () =>
          txApi.create(t.groupId, {
            type: t.type,
            amount: t.amount,
            categoryId: t.categoryId,
            description: t.description,
            date: t.date,
          }),
        false,
      ),
    deleteTransaction: (id) => run(() => txApi.remove(id)),

    // ---------- Запросы на покупку ----------
    createRequest: (r) =>
      run(
        () =>
          txApi.createRequest(r.groupId, {
            title: r.title,
            amount: r.amount,
            categoryId: r.categoryId,
            comment: r.comment,
            link: r.link,
            priority: r.priority,
          }),
        false,
      ),
    reviewRequest: (id, approve, comment) => run(() => (approve ? txApi.approve(id, comment) : txApi.reject(id, comment))),
    cancelRequest: (id) => run(() => txApi.cancelRequest(id)),

    // ---------- Планы ----------
    createPlan: (groupId, p) => run(() => txApi.createPlan(groupId, p), false),
    updatePlan: (id, patch) => run(() => txApi.updatePlan(id, patch), false),
    completePlan: (id, body = {}) => run(() => txApi.completePlan(id, body)),
    skipPlan: (id) => run(() => txApi.skipPlan(id)),
    deletePlan: (id) => run(() => txApi.removePlan(id)),

    // ---------- Уведомления ----------
    markNotificationRead: (id) => markRead([id]),
    markAllNotificationsRead: () => markRead(notifications.map((n) => n.id)),
  };

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
