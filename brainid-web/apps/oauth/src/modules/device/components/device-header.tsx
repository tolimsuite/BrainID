import { MonitorSmartphoneIcon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
import { useI18n } from '../../../i18n';

export function DeviceHeader() {
  const { t } = useI18n();

  return (
    <AuthPageHeader
      icon={<MonitorSmartphoneIcon className="size-6" />}
      title={t('device.title')}
      description={t('device.subtitle')}
    />
  );
}
