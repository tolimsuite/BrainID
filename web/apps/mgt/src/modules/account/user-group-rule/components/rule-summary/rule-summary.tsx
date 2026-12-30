import { useTranslation } from '@brainid/site-i18n/react';
import type { ReactElement } from 'react';

import type { RuleGroup } from '../../rule';
import { summarizeRule } from '../../rule';
import { useOrganizationNames } from './use-organization-names';
import { usePositionNames } from './use-position-names';
import { useUserGroupNames } from './use-user-group-names';

export interface RuleSummaryProps {
  rule: RuleGroup;
}

export const RuleSummary = ({ rule }: RuleSummaryProps): ReactElement => {
  const t = useTranslation();
  const organizationNames = useOrganizationNames(rule);
  const userGroupNames = useUserGroupNames(rule);
  const positionNames = usePositionNames(rule);
  return (
    <div>{summarizeRule(rule, t, organizationNames, userGroupNames, positionNames)}</div>
  );
};

export default RuleSummary;
