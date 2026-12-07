import { MonitorSmartphoneIcon } from 'lucide-react';

import { useI18n } from '../../../i18n';

export function DeviceHeader() {
  const { t } = useI18n();

  return (
    <div className="flex flex-col items-center gap-3 text-center">
      <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
        <MonitorSmartphoneIcon className="size-6" />
      </span>
      <div className="space-y-1">
        <h1 className="text-xl font-semibold">{t('device.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('device.subtitle')}</p>
      </div>
    </div>
  );
}
