/**
 * Эндпоинты бэкенда (docs/API.md) и приведение ответов к типам фронта (src/types).
 */
import type { Goal, Group, GroupMember, GroupType, Plan, PlanRepeat, PurchaseRequest, RequestPriority, Role, Transaction, TransactionType, User } from '../types';
import { http, type AuthTokens } from './client';

// ---------------------------------------------------------------- ответы сервера

export interface ApiUser {
  id: string;
  firstName: string | null;
  lastName: string | null;
  email: string;
  emailVerified?: boolean;
  country: string | null;
  baseCurrency: string | null;
  avatarColor: string | null;
  createdAt: string | null;
}

export interface AuthResponse extends AuthTokens {
  expiresIn?: number;
  user: ApiUser;
}

interface ApiMember {
  userId: string;
  role: Role;
  joinedAt: string;
  monthlyLimit: number | null;
  user: { firstName: string; lastName: string; email: string; avatarColor: string } | null;
}

export interface ApiGroup {
  id: string;
  name: string;
  description: string | null;
  icon: string | null;
  currency: string;
  ownerId: string;
  inviteCode?: string | null;
  createdAt: string;
  budgets: Record<string, number>;
  members: ApiMember[];
  myRole: Role;
  type: GroupType;
  hasIncome: boolean;
  monthlyBudget: number | null;
  archived: boolean;
  goals: ApiGoal[];
}

interface ApiGoal {
  id: string;
  title: string;
  icon: string | null;
  targetAmount: number;
  savedAmount: number;
  deadline: string | null;
}

interface ApiPlan {
  id: string;
  groupId: string;
  title: string;
  type: TransactionType;
  amount: number;
  categoryId: string;
  nextDate: string;
  repeat: PlanRepeat;
  anchorDay: number;
  active: boolean;
  authorId: string;
}

interface ApiTransaction {
  id: string;
  groupId: string;
  type: TransactionType;
  amount: number;
  categoryId: string;
  description: string | null;
  authorId: string;
  date: string;
  requestId: string | null;
}

interface ApiRequest {
  id: string;
  groupId: string;
  authorId: string;
  title: string;
  amount: number;
  categoryId: string;
  comment: string | null;
  link: string | null;
  priority: RequestPriority;
  status: PurchaseRequest['status'];
  createdAt: string;
  reviewedBy: string | null;
  reviewComment: string | null;
  reviewedAt: string | null;
}

interface Page<T> {
  items: T[];
  total: number;
  page: number;
  size: number;
}

// ---------------------------------------------------------------- приведение типов

export function toUser(u: ApiUser): User {
  return {
    id: u.id,
    firstName: u.firstName ?? '',
    lastName: u.lastName ?? '',
    email: u.email,
    country: u.country ?? 'RU',
    baseCurrency: u.baseCurrency ?? 'RUB',
    avatarColor: u.avatarColor ?? '#4f46e5',
    createdAt: u.createdAt ?? new Date().toISOString(),
  };
}

export function toGroup(g: ApiGroup): Group {
  const members: GroupMember[] = g.members.map((m) => ({
    userId: m.userId,
    role: m.role,
    joinedAt: m.joinedAt,
    monthlyLimit: m.monthlyLimit ?? undefined,
  }));
  return {
    id: g.id,
    name: g.name,
    description: g.description ?? '',
    icon: g.icon ?? '💰',
    currency: g.currency,
    ownerId: g.ownerId,
    inviteCode: g.inviteCode ?? '',
    members,
    budgets: Object.fromEntries(Object.entries(g.budgets ?? {}).map(([k, v]) => [k, Number(v)])),
    createdAt: g.createdAt,
    type: g.type ?? 'shared',
    hasIncome: g.hasIncome ?? true,
    monthlyBudget: g.monthlyBudget == null ? null : Number(g.monthlyBudget),
    archived: g.archived ?? false,
    goals: (g.goals ?? []).map(toGoal),
  };
}

export function toGoal(g: ApiGoal): Goal {
  return {
    id: g.id,
    title: g.title,
    icon: g.icon ?? '🎯',
    targetAmount: Number(g.targetAmount),
    savedAmount: Number(g.savedAmount),
    deadline: g.deadline,
  };
}

function toPlan(p: ApiPlan): Plan {
  return { ...p, amount: Number(p.amount) };
}

/** Участники групп как User: имена приходят из groupservice (он берёт их у authservice). */
export function usersFromGroups(groups: ApiGroup[]): User[] {
  const map = new Map<string, User>();
  for (const g of groups) {
    for (const m of g.members) {
      if (!m.user || map.has(m.userId)) continue;
      map.set(m.userId, {
        id: m.userId,
        firstName: m.user.firstName ?? '',
        lastName: m.user.lastName ?? '',
        email: m.user.email ?? '',
        country: '',
        baseCurrency: '',
        avatarColor: m.user.avatarColor ?? '#94a3b8',
        createdAt: m.joinedAt,
      });
    }
  }
  return [...map.values()];
}

function toTransaction(t: ApiTransaction): Transaction {
  return {
    id: t.id,
    groupId: t.groupId,
    type: t.type,
    amount: Number(t.amount),
    categoryId: t.categoryId,
    description: t.description ?? '',
    authorId: t.authorId,
    date: t.date,
    requestId: t.requestId ?? undefined,
  };
}

function toRequest(r: ApiRequest): PurchaseRequest {
  return {
    id: r.id,
    groupId: r.groupId,
    authorId: r.authorId,
    title: r.title,
    amount: Number(r.amount),
    categoryId: r.categoryId,
    comment: r.comment ?? '',
    link: r.link ?? undefined,
    priority: r.priority,
    status: r.status,
    createdAt: r.createdAt,
    reviewedBy: r.reviewedBy ?? undefined,
    reviewComment: r.reviewComment ?? undefined,
    reviewedAt: r.reviewedAt ?? undefined,
  };
}

const enc = encodeURIComponent;

// ---------------------------------------------------------------- authservice

export const authApi = {
  login: (email: string, password: string) =>
    http.publicPost<AuthResponse>('/auth/login', { email: email.trim(), password, rememberMe: true }),
  register: (input: { firstName: string; lastName: string; email: string; password: string; country: string }) =>
    http.publicPost<AuthResponse>('/auth/register', { ...input, rememberMe: true }),
  logout: () => http.post<void>('/auth/logout'),
  forgotPassword: (email: string) => http.publicPost<void>('/auth/forgot-password', { email: email.trim() }),
  resetPassword: (token: string, newPassword: string) =>
    http.publicPost<void>('/auth/reset-password', { token, newPassword }),
  verifyEmail: (token: string) => http.publicPost<void>('/auth/verify-email', { token }),

  me: async () => toUser(await http.get<ApiUser>('/users/me')),
  updateMe: async (patch: Partial<Pick<User, 'firstName' | 'lastName' | 'country' | 'baseCurrency' | 'avatarColor'>>) =>
    toUser(await http.patch<ApiUser>('/users/me', patch)),
  changeEmail: (newEmail: string, password: string) =>
    http.post<void>('/users/me/email', { newEmail: newEmail.trim(), password }),
  changePassword: (currentPassword: string, newPassword: string) =>
    http.post<void>('/users/me/password', { currentPassword, newPassword }),
  deleteMe: () => http.del<void>('/users/me'),
};

// ---------------------------------------------------------------- groupservice

export const groupApi = {
  myGroups: () => http.get<ApiGroup[]>('/groups'),
  create: (input: Pick<Group, 'name' | 'description' | 'icon' | 'currency' | 'hasIncome'>) =>
    http.post<ApiGroup>('/groups', input),
  update: (id: string, patch: Partial<Pick<Group, 'name' | 'description' | 'icon' | 'currency' | 'hasIncome'>>) =>
    http.patch<ApiGroup>(`/groups/${enc(id)}`, patch),
  remove: (id: string) => http.del<void>(`/groups/${enc(id)}`),
  join: (code: string) => http.post<ApiGroup>('/groups/join', { code: code.trim() }),
  leave: (id: string) => http.post<void>(`/groups/${enc(id)}/leave`),
  regenerateInvite: (id: string) => http.post<{ inviteCode: string }>(`/groups/${enc(id)}/invite-code`),
  updateMember: (groupId: string, userId: string, patch: { role?: Role; monthlyLimit?: number | null }) =>
    http.patch<ApiGroup>(`/groups/${enc(groupId)}/members/${enc(userId)}`, patch),
  removeMember: (groupId: string, userId: string) => http.del<void>(`/groups/${enc(groupId)}/members/${enc(userId)}`),
  setBudgets: (groupId: string, budgets: Record<string, number>) =>
    http.put<Record<string, number>>(`/groups/${enc(groupId)}/budgets`, budgets),
  setMonthlyBudget: (groupId: string, amount: number | null) =>
    http.put<ApiGroup>(`/groups/${enc(groupId)}/monthly-budget`, { amount }),
  archive: (groupId: string) => http.post<ApiGroup>(`/groups/${enc(groupId)}/archive`),
  unarchive: (groupId: string) => http.post<ApiGroup>(`/groups/${enc(groupId)}/unarchive`),

  createGoal: (groupId: string, goal: Pick<Goal, 'title' | 'icon' | 'targetAmount' | 'deadline'>) =>
    http.post<ApiGoal>(`/groups/${enc(groupId)}/goals`, goal),
  updateGoal: (
    groupId: string,
    goalId: string,
    patch: Partial<Pick<Goal, 'title' | 'icon' | 'targetAmount' | 'deadline'>> & { clearDeadline?: boolean },
  ) => http.patch<ApiGoal>(`/groups/${enc(groupId)}/goals/${enc(goalId)}`, patch),
  depositGoal: (groupId: string, goalId: string, amount: number) =>
    http.post<ApiGoal>(`/groups/${enc(groupId)}/goals/${enc(goalId)}/deposit`, { amount }),
  deleteGoal: (groupId: string, goalId: string) => http.del<void>(`/groups/${enc(groupId)}/goals/${enc(goalId)}`),
};

// ---------------------------------------------------------------- transactionservice

const PAGE_SIZE = 100;

export const txApi = {
  /** Все операции группы: постранично, пока не заберём total. */
  async allTransactions(groupId: string): Promise<Transaction[]> {
    const result: Transaction[] = [];
    for (let page = 1; ; page++) {
      const p = await http.get<Page<ApiTransaction>>(
        `/groups/${enc(groupId)}/transactions?page=${page}&size=${PAGE_SIZE}`,
      );
      result.push(...p.items.map(toTransaction));
      if (p.items.length < PAGE_SIZE || result.length >= p.total) return result;
    }
  },
  create: async (groupId: string, t: Pick<Transaction, 'type' | 'amount' | 'categoryId' | 'description' | 'date'>) =>
    toTransaction(await http.post<ApiTransaction>(`/groups/${enc(groupId)}/transactions`, t)),
  remove: (id: string) => http.del<void>(`/transactions/${enc(id)}`),

  /** Запросы по всем моим группам: взрослые видят все, ребёнок — только свои. */
  myRequests: async () => (await http.get<ApiRequest[]>('/requests')).map(toRequest),
  createRequest: async (
    groupId: string,
    r: Pick<PurchaseRequest, 'title' | 'amount' | 'categoryId' | 'comment' | 'link' | 'priority'>,
  ) => toRequest(await http.post<ApiRequest>(`/groups/${enc(groupId)}/requests`, r)),
  approve: (id: string, comment: string) =>
    http.post<ApiRequest>(`/requests/${enc(id)}/approve`, { comment: comment || null }),
  reject: (id: string, comment: string) =>
    http.post<ApiRequest>(`/requests/${enc(id)}/reject`, { comment: comment || null }),
  cancelRequest: (id: string) => http.del<void>(`/requests/${enc(id)}`),

  /** Планы по всем моим группам */
  myPlans: async () => (await http.get<ApiPlan[]>('/plans')).map(toPlan),
  createPlan: async (
    groupId: string,
    p: Pick<Plan, 'title' | 'type' | 'amount' | 'categoryId' | 'repeat'> & { date: string },
  ) => toPlan(await http.post<ApiPlan>(`/groups/${enc(groupId)}/plans`, p)),
  updatePlan: async (
    id: string,
    patch: Partial<Pick<Plan, 'title' | 'amount' | 'categoryId' | 'repeat' | 'active'>> & { date?: string },
  ) => toPlan(await http.patch<ApiPlan>(`/plans/${enc(id)}`, patch)),
  completePlan: (id: string, body: { amount?: number; date?: string }) =>
    http.post<{ transaction: ApiTransaction; plan: ApiPlan | null }>(`/plans/${enc(id)}/complete`, body),
  skipPlan: (id: string) => http.post<ApiPlan | void>(`/plans/${enc(id)}/skip`),
  removePlan: (id: string) => http.del<void>(`/plans/${enc(id)}`),
};
