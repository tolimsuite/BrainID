import { MailCheckIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { useI18n } from '../../../i18n';

export function InvitationHeader() {
  const { t } = useI18n();

  return (
    <AuthPageHeader
      icon={<MailCheckIcon className="size-6" />}
      title={t('invitation.title')}
      description={t('invitation.subtitle')}
    />
  );
}
