import type { RuleGroup } from '../../../user-group-rule';

export type UserGroupType = 'static' | 'dynamic';

export interface UserGroupFormValues {
  name?: string;
  code?: string;
  remark?: string;
  groupType?: UserGroupType;
  filterRule?: RuleGroup;
}
