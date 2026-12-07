import type { GroupMemberView, GroupView } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];

export interface SelectOption {
  value: string;
  label: string;
}

export function memberName(member: GroupMemberView): string {
  return member.displayName || member.memberName || member.username || member.memberId || '';
}

export function memberKey(member: GroupMemberView): string {
  return member.memberId ?? member.id ?? '';
}

export function toGroupOptions(groups: GroupView[]): SelectOption[] {
  return groups.map((group) => ({
    value: group.id ?? '',
    label: group.groupName ?? group.groupCode ?? group.id ?? ''
  }));
}
