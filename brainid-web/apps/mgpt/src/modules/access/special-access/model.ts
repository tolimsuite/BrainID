import type { AccessView } from '@brainid/api-client';
import type { AccessSubjectType } from '../../../services/access-control';

export const PAGE_SIZES = [10, 20, 50];
export const SUBJECT_TYPES: AccessSubjectType[] = ['GROUP', 'ORG', 'USER'];
export const SUBJECT_LABEL_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.group',
  ORG: 'accessControl.subject.org',
  USER: 'accessControl.subject.user'
};
export const SUBJECT_PLACEHOLDER_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.placeholderGroup',
  ORG: 'accessControl.subject.placeholderOrg',
  USER: 'accessControl.subject.placeholderUser'
};
export const SUBJECT_EMPTY_KEYS: Record<AccessSubjectType, string> = {
  GROUP: 'accessControl.subject.emptyGroup',
  ORG: 'accessControl.subject.emptyOrg',
  USER: 'accessControl.subject.emptyUser'
};

export type SubjectOption = { value: string; label: string };
export type AccessRow = AccessView & {
  subjectType?: AccessSubjectType | 'ALL';
  subjectId?: string;
  includeDescendants?: number;
};

export function appIconSrc(iconBase64: string | undefined): string | null {
  if (!iconBase64) {
    return null;
  }
  return iconBase64.startsWith('data:') ? iconBase64 : `data:image/png;base64,${iconBase64}`;
}

export function subjectDisplay(
  access: AccessRow,
  options: Record<AccessSubjectType, SubjectOption[]>,
  selectedSubjectLabel: string,
  t: (key: string) => string
): string {
  if (access.subjectType === 'ALL') {
    return t('accessControl.subject.all');
  }
  if (access.subjectType === 'GROUP') {
    return access.groupName ?? selectedSubjectLabel;
  }
  if (access.subjectType) {
    const match = options[access.subjectType].find((option) => option.value === access.subjectId);
    return match?.label ?? access.subjectId ?? selectedSubjectLabel;
  }
  return access.groupName || access.groupId || selectedSubjectLabel;
}
