import type { InstitutionSummary } from '@brainid/authentication';

import { useI18n } from '../i18n';

export function Brand({ institution }: { institution?: InstitutionSummary }) {
  const { t } = useI18n();
  const title =
    institution?.frontTitle || institution?.fullName || institution?.name || t('app.name');

  return (
    <div className="flex min-w-0 items-center gap-3">
      {institution?.logo ? (
        <img src={institution.logo} alt="" className="size-9 rounded-lg object-contain" />
      ) : (
        <div className="grid size-9 place-items-center rounded-lg bg-primary text-sm font-semibold text-primary-foreground">
          B
        </div>
      )}
      <div className="min-w-0">
        <p className="truncate text-sm font-semibold">{title}</p>
        <p className="truncate text-xs text-muted-foreground">
          {institution?.description || t('app.subtitle')}
        </p>
      </div>
    </div>
  );
}
