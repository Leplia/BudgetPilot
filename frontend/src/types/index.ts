/** Роль пользователя внутри конкретной финансовой группы */
export type Role = 'leader' | 'parent' | 'child';

export type CurrencyCode = string;

export interface User {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  country: string; // ISO-код страны, напр. "RU"
  baseCurrency: CurrencyCode; // валюта, в которой показываются сводки
  avatarColor: string;
  createdAt: string;
}

export interface GroupMember {
  userId: string;
  role: Role;
  joinedAt: string;
  /** Лимит трат в месяц для участника (используется для детей) */
  monthlyLimit?: number;
}

export interface Group {
  id: string;
  name: string;
  description: string;
  icon: string;
  currency: CurrencyCode;
  ownerId: string;
  inviteCode: string;
  members: GroupMember[];
  /** Месячные лимиты по категориям: categoryId -> сумма */
  budgets: Record<string, number>;
  createdAt: string;
  /** personal — личный счёт (только владелец), shared — общая группа */
  type: GroupType;
  /** false — группа только тратит: доходов нет, вместо баланса показываются траты */
  hasIncome: boolean;
  /** Общий бюджет на месяц; null — сумма лимитов по категориям */
  monthlyBudget: number | null;
  /** Архив: только просмотр */
  archived: boolean;
  goals: Goal[];
}

export type GroupType = 'personal' | 'shared';

/** Цель накоплений группы */
export interface Goal {
  id: string;
  title: string;
  icon: string;
  targetAmount: number;
  savedAmount: number;
  deadline: string | null;
}

export type TransactionType = 'income' | 'expense';

export interface Category {
  id: string;
  name: string;
  icon: string;
  color: string;
  type: TransactionType;
}

export interface Transaction {
  id: string;
  groupId: string;
  type: TransactionType;
  amount: number; // в валюте группы
  categoryId: string;
  description: string;
  authorId: string;
  date: string; // ISO
  requestId?: string; // если трата создана из одобренного запроса
}

export type RequestStatus = 'pending' | 'approved' | 'rejected';
export type RequestPriority = 'low' | 'medium' | 'high';

export interface PurchaseRequest {
  id: string;
  groupId: string;
  authorId: string;
  title: string;
  amount: number;
  categoryId: string;
  comment: string;
  link?: string;
  priority: RequestPriority;
  status: RequestStatus;
  createdAt: string;
  reviewedBy?: string;
  reviewComment?: string;
  reviewedAt?: string;
}

export type PlanRepeat = 'none' | 'weekly' | 'monthly';

/** Запланированный доход или расход (transactionservice) */
export interface Plan {
  id: string;
  groupId: string;
  title: string;
  type: TransactionType;
  amount: number;
  categoryId: string;
  /** Дата ближайшего платежа, YYYY-MM-DD */
  nextDate: string;
  repeat: PlanRepeat;
  /** День месяца для ежемесячного плана */
  anchorDay: number;
  active: boolean;
  authorId: string;
}

export interface AppNotification {
  id: string;
  userId: string;
  text: string;
  createdAt: string;
  read: boolean;
  link?: string;
}

export interface Database {
  users: User[];
  groups: Group[];
  transactions: Transaction[];
  requests: PurchaseRequest[];
  plans: Plan[];
  notifications: AppNotification[];
}
