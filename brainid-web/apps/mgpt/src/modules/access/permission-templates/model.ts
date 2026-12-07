export interface SubjectOption {
  id: string;
  name: string;
}

export const PERMISSION_TEMPLATE_TABS = ['groups', 'roles'] as const;

export function subjectIds(rows: Array<{ resourceId: string }>): string {
  return rows.map((row) => row.resourceId).join(', ');
}

export function splitResourceIds(value: string): string[] {
  return value
    .split(',')
    .map((id) => id.trim())
    .filter(Boolean);
}
