import { useState, type FormEvent } from 'react';

import { useI18n } from '../../../../i18n';
import {
  lookupEffectiveRoles,
  lookupGroup,
  lookupGroupMembersIn,
  lookupGroupsInRole,
  lookupGroupsWithoutMember,
  lookupGroupTree,
  lookupOrganization,
  lookupResourceTree,
  lookupRoleChain,
  lookupRoleMemberCount,
  lookupRoleMembersIn,
  lookupRolesWithoutMember,
  lookupSessionPolicy,
  lookupUserById,
  lookupUserByUsername
} from '../../../../services/identity-tools';
import { describeError } from '../../../../utils/errors';
import { lookupNeedsId, type LookupType } from '../model';

export function useLookup() {
  const { t } = useI18n();
  const [lookupType, setLookupType] = useState<LookupType>('userById');
  const [lookupId, setLookupId] = useState('');
  const [lookupAppId, setLookupAppId] = useState('');
  const [lookupResult, setLookupResult] = useState('');
  const [lookingUp, setLookingUp] = useState(false);

  function changeLookupType(value: string | null | undefined) {
    setLookupType(String(value ?? 'userById') as LookupType);
    setLookupResult('');
  }

  async function runLookup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (lookingUp) {
      return;
    }
    setLookingUp(true);
    try {
      let result: unknown;
      switch (lookupType) {
        case 'userById':
          result = await lookupUserById(lookupId.trim());
          break;
        case 'userByUsername':
          result = await lookupUserByUsername(lookupId.trim());
          break;
        case 'organizationById':
          result = await lookupOrganization(lookupId.trim());
          break;
        case 'groupById':
          result = await lookupGroup(lookupId.trim());
          break;
        case 'roleChain':
          result = await lookupRoleChain(lookupId.trim());
          break;
        case 'effectiveRoles':
          result = await lookupEffectiveRoles(lookupId.trim());
          break;
        case 'resourceTree':
          result = await lookupResourceTree(lookupAppId.trim() || undefined);
          break;
        case 'groupMembersIn':
          result = await lookupGroupMembersIn(lookupId.trim());
          break;
        case 'groupsWithoutMember':
          result = await lookupGroupsWithoutMember();
          break;
        case 'roleMembersIn':
          result = await lookupRoleMembersIn(lookupId.trim());
          break;
        case 'roleMemberCount':
          result = await lookupRoleMemberCount(lookupId.trim());
          break;
        case 'rolesWithoutMember':
          result = await lookupRolesWithoutMember();
          break;
        case 'groupsInRole':
          result = await lookupGroupsInRole(lookupId.trim());
          break;
        case 'groupTree':
          result = await lookupGroupTree();
          break;
        case 'sessionPolicy':
          result = await lookupSessionPolicy();
          break;
      }
      setLookupResult(JSON.stringify(result, null, 2) ?? '');
    } catch (error) {
      setLookupResult(describeError(error, t('common.loadFailed')));
    } finally {
      setLookingUp(false);
    }
  }

  return {
    lookupType,
    lookupId,
    setLookupId,
    lookupAppId,
    setLookupAppId,
    lookupResult,
    lookingUp,
    needsId: lookupNeedsId(lookupType),
    changeLookupType,
    runLookup
  };
}

export type LookupState = ReturnType<typeof useLookup>;
