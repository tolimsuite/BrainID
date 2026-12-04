import { CircleCheckIcon } from 'lucide-react';

import { StatusLayout } from '../../components/status-layout';
import { useI18n } from '../../i18n';

export function LoginSuccessPage() {
  const { t } = useI18n();

  return (
    <StatusLayout>
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
          <CircleCheckIcon className="size-6" />
        </span>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('login.successTitle')}</h1>
          <p className="text-sm text-muted-foreground">{t('login.successHint')}</p>
        </div>
      </div>
    </StatusLayout>
  );
}
