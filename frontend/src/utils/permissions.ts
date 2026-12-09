import type { Group, Role } from '../types';

/**
 * Матрица прав по ролям.
 * leader — всё; parent — деньги и запросы; child — только просмотр и запросы на покупку.
 */
export const permissions = {
  addTransactions: (r: Role) => r === 'leader' || r === 'parent',
  setBudgets: (r: Role) => r === 'leader' || r === 'parent',
  reviewRequests: (r: Role) => r === 'leader' || r === 'parent',
  createRequests: (r: Role) => r === 'child',
  manageMembers: (r: Role) => r === 'leader',
  editGroup: (r: Role) => r === 'leader',
  managePlans: (r: Role) => r === 'leader' || r === 'parent',
  manageGoals: (r: Role) => r === 'leader' || r === 'parent',
  archiveGroup: (r: Role) => r === 'leader',
};

export function getRole(group: Group | undefined, userId: string | undefined): Role | undefined {
  if (!group || !userId) return undefined;
  return group.members.find((m) => m.userId === userId)?.role;
}
