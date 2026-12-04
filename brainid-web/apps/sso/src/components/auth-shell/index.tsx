import type { ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { LoginLayout } from '../login-layout';

type AuthShellProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function AuthShell({ institution, children }: AuthShellProps) {
  return (
    <LoginLayout institution={institution} size="compact">
      <div className="p-8">{children}</div>
    </LoginLayout>
  );
}
