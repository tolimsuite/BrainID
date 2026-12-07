export const GOVERNANCE_TABS = ['reviews', 'sod-rules', 'sod-violations'] as const;

export const SOD_SEVERITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;

export type ReviewStatusTone = 'neutral' | 'success' | 'info';

export function reviewStatusTone(status: string): ReviewStatusTone {
  if (status === 'CLOSED') {
    return 'neutral';
  }
  if (status === 'OPEN') {
    return 'success';
  }
  return 'info';
}

export type ReviewDecisionTone = 'success' | 'danger' | 'neutral';

export function reviewDecisionTone(decision: string): ReviewDecisionTone {
  return decision === 'APPROVE' ? 'success' : decision === 'REVOKE' ? 'danger' : 'neutral';
}

export type SodSeverityTone = 'danger' | 'warning' | 'info';

export function sodSeverityTone(severity: string): SodSeverityTone {
  return severity === 'CRITICAL' || severity === 'HIGH'
    ? 'danger'
    : severity === 'MEDIUM'
      ? 'warning'
      : 'info';
}
