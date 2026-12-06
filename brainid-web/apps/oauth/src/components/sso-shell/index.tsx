import type { ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { LoginLayout } from '../login-layout';

type SsoShellProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function SsoShell({ institution, children }: SsoShellProps) {
  return (
    <LoginLayout institution={institution} size="compact">
      <div className="p-8">{children}</div>
    </LoginLayout>
  );
}
