import type { InvitationValidation } from '@brainid/authentication';

import { useI18n } from '../../../i18n';

type InvitationSummaryProps = {
  validation: InvitationValidation | null;
  expires: string;
};

export function InvitationSummary({ validation, expires }: InvitationSummaryProps) {
  const { t } = useI18n();

  return (
    <div className="space-y-2 rounded-lg bg-muted px-4 py-3 text-sm">
      {validation?.orgName ? (
        <div className="flex items-center justify-between gap-3">
          <span className="text-muted-foreground">{t('invitation.orgLabel')}</span>
          <span className="min-w-0 truncate font-medium">{validation.orgName}</span>
        </div>
      ) : null}
      {validation?.email ? (
        <div className="flex items-center justify-between gap-3">
          <span className="text-muted-foreground">{t('invitation.emailLabel')}</span>
          <span className="min-w-0 truncate font-medium">{validation.email}</span>
        </div>
      ) : null}
      {expires ? (
        <div className="flex items-center justify-between gap-3">
          <span className="text-muted-foreground">{t('invitation.expiresLabel')}</span>
          <span className="min-w-0 truncate font-medium">{expires}</span>
        </div>
      ) : null}
    </div>
  );
}
