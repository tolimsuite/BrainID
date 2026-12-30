import { OrgTreeSelect, PositionSelect, UserGroupSelect, UserSelect } from '@brainid/site-ui';
import { useTranslation } from '@brainid/site-i18n/react';
import type { SelectProps } from 'antd';
import type { ReactElement } from 'react';

import type { PasswordPolicySubjectType } from '../data';
import {
  fetchPolicyOrgChildren,
  fetchPolicyOrgRoot,
  fetchPolicyPositions,
  fetchPolicyUserGroups,
  fetchPolicyUsersByIds,
  searchPolicyUsers
} from '../service';

interface SubjectIdsSelectProps
  extends Omit<SelectProps, 'onSearch' | 'options' | 'popupClassName'> {
  subjectType?: PasswordPolicySubjectType;
}

export const SubjectIdsSelect = ({
  subjectType,
  ...rest
}: SubjectIdsSelectProps): ReactElement => {
  const t = useTranslation();
  if (subjectType === 'USER_GROUP') {
    return (
      <UserGroupSelect
        {...rest}
        fetchPage={fetchPolicyUserGroups}
        mode="multiple"
        placeholder={t(
          'pages.setting.security.password_policy.form.subject_ids.user_group.placeholder'
        )}
      />
    );
  }
  if (subjectType === 'POSITION') {
    return (
      <PositionSelect
        {...rest}
        fetchPositions={fetchPolicyPositions}
        mode="multiple"
        placeholder={t(
          'pages.setting.security.password_policy.form.subject_ids.position.placeholder'
        )}
      />
    );
  }
  if (subjectType === 'ORGANIZATION') {
    const value = rest.value as string[] | undefined;
    const onChange = rest.onChange as ((nextValue: string[] | undefined) => void) | undefined;
    return (
      <OrgTreeSelect
        value={value}
        onChange={(nextValue) => onChange?.(nextValue as unknown as string[])}
        fetchRoot={fetchPolicyOrgRoot}
        fetchChildren={fetchPolicyOrgChildren}
        checkable
        treeCheckStrictly={false}
        placeholder={t(
          'pages.setting.security.password_policy.form.subject_ids.organization.placeholder'
        )}
      />
    );
  }
  return (
    <UserSelect
      {...rest}
      searchUsers={searchPolicyUsers}
      fetchUsersByIds={fetchPolicyUsersByIds}
      mode="multiple"
      placeholder={t('pages.setting.security.password_policy.form.subject_ids.placeholder')}
    />
  );
};

export default SubjectIdsSelect;
