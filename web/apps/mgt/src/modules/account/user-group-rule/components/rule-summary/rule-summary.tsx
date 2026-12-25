import { useTranslation } from '@brainid/site-i18n/react';
import type { ReactElement } from 'react';

import type { RuleGroup } from '../../rule';
import { summarizeRule } from '../../rule';
import { useOrganizationNames } from './use-organization-names';

export interface RuleSummaryProps {
  rule: RuleGroup;
}

export const RuleSummary = ({ rule }: RuleSummaryProps): ReactElement => {
  const t = useTranslation();
  const organizationNames = useOrganizationNames(rule);
  return <div>{summarizeRule(rule, t, organizationNames)}</div>;
};

export default RuleSummary;
