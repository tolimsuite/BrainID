import { apiGet, unwrapPayload } from './http';

export interface SecurityReport {
  failedLoginsByDay: Array<{ date: string; count: number }>;
  failedLoginsByReason: Array<{ reason: string; count: number }>;
  riskyLogins: { low: number; medium: number; high: number };
  mfaAdoption: { usersWithMfa: number; totalActiveUsers: number; percentage: number };
  activeSessions: number;
  invitations: { pending: number; accepted: number };
  events: { total: number; byType: Array<{ type: string; count: number }> };
}

export interface Milestone {
  key: string;
  label: string;
  achieved: boolean;
  achievedAt?: string;
}

export async function fetchSecurityReport(): Promise<SecurityReport> {
  return unwrapPayload<SecurityReport>(await apiGet<unknown>('/dashboard/security'));
}

export async function fetchMilestones(): Promise<Milestone[]> {
  return unwrapPayload<Milestone[]>(await apiGet<unknown>('/dashboard/milestones'));
}
