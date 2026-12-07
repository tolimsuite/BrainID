import { useEffect, useMemo, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { AccessSubjectType } from '../../../../services/access-control';
import { fetchGroups } from '../../../../services/groups';
import { fetchOrganizations } from '../../../../services/organizations';
import { fetchUsers } from '../../../../services/users';
import { describeError } from '../../../../utils/errors';
import type { SubjectOption } from '../model';

export function useAccessSubjects() {
  const { t } = useI18n();
  const [options, setOptions] = useState<Record<AccessSubjectType, SubjectOption[]>>({
    GROUP: [],
    ORG: [],
    USER: []
  });
  const [subjectType, setSubjectType] = useState<AccessSubjectType>('GROUP');
  const [subjectId, setSubjectId] = useState('');
  const [includeDescendants, setIncludeDescendants] = useState(false);

  useEffect(() => {
    void Promise.all([
      fetchGroups({ pageNumber: 1, pageSize: 500 }),
      fetchOrganizations({ pageNumber: 1, pageSize: 500 }),
      fetchUsers({ pageNumber: 1, pageSize: 500 })
    ])
      .then(([groups, organizations, users]) => {
        const nextOptions: Record<AccessSubjectType, SubjectOption[]> = {
          GROUP: (groups.rows ?? [])
            .filter((group) => group.id)
            .map((group) => ({
              value: group.id as string,
              label: group.groupName ?? (group.id as string)
            })),
          ORG: (organizations.rows ?? [])
            .filter((org) => org.id)
            .map((org) => ({
              value: org.id as string,
              label: org.orgName ?? org.fullName ?? (org.id as string)
            })),
          USER: (users.rows ?? [])
            .filter((user) => user.id)
            .map((user) => ({
              value: user.id as string,
              label: user.displayName || user.username || user.email || (user.id as string)
            }))
        };
        setOptions(nextOptions);
        setSubjectId((current) => current || nextOptions.GROUP[0]?.value || '');
      })
      .catch((error) => {
        toast.error(describeError(error, t('accessControl.loadFailed')), {
          id: 'access-groups'
        });
      });
  }, [t]);

  const selectedSubjectLabel = useMemo(
    () => options[subjectType].find((option) => option.value === subjectId)?.label ?? '',
    [options, subjectId, subjectType]
  );

  function changeSubjectType(value: string) {
    const nextType = value as AccessSubjectType;
    setSubjectType(nextType);
    setSubjectId(options[nextType][0]?.value ?? '');
    setIncludeDescendants(false);
  }

  function changeSubjectId(value: string | null) {
    setSubjectId(value ?? '');
  }

  function changeIncludeDescendants(checked: boolean) {
    setIncludeDescendants(checked);
  }

  return {
    options,
    subjectType,
    subjectId,
    includeDescendants,
    selectedSubjectLabel,
    changeSubjectType,
    changeSubjectId,
    changeIncludeDescendants
  };
}
