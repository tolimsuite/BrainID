import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { usePasswordPolicySettings } from '../hooks/use-password-policy-settings';
import { PasswordPolicyCharactersSection } from './password-policy-characters-section';
import { PasswordPolicyComplexitySection } from './password-policy-complexity-section';
import { PasswordPolicyLengthSection } from './password-policy-length-section';
import { PasswordPolicyLockoutSection } from './password-policy-lockout-section';
import { PasswordPolicyPageHeader } from './password-policy-page-header';
import {
  PasswordPolicyLoadErrorCard,
  PasswordPolicyLoadingCard
} from './password-policy-page-states';

export function PasswordPolicyPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const policy = usePasswordPolicySettings();

  return (
    <div ref={scope}>
      <form onSubmit={policy.handleSubmit} className="space-y-6">
        <PasswordPolicyPageHeader
          loading={policy.loading}
          saving={policy.saving}
          failed={policy.failed}
          onRefresh={policy.reload}
        />

        {policy.loading ? (
          <PasswordPolicyLoadingCard />
        ) : policy.failed ? (
          <PasswordPolicyLoadErrorCard onRetry={policy.reload} />
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <PasswordPolicyLengthSection form={policy.form} onChange={policy.setField} />
            <PasswordPolicyCharactersSection form={policy.form} onChange={policy.setField} />
            <PasswordPolicyComplexitySection form={policy.form} onChange={policy.setField} />
            <PasswordPolicyLockoutSection form={policy.form} onChange={policy.setField} />
          </Card>
        )}
      </form>
    </div>
  );
}
