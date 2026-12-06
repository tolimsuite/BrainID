import type { ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { LoginLayout } from '../login-layout';

type OAuthShellProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function OAuthShell({ institution, children }: OAuthShellProps) {
  return (
    <LoginLayout institution={institution} size="compact">
      <div className="p-8">{children}</div>
    </LoginLayout>
  );
}
