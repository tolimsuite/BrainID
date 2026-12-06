import brandLogo from '@brand-assets/BrainID.svg';

import type { InstitutionSummary } from '@brainid/authentication';

import type { LoginBranding } from '../../utils/branding';
import { useI18n } from '../../i18n';

export function Brand({
  institution,
  branding
}: {
  institution?: InstitutionSummary;
  branding?: LoginBranding | null;
}) {
  const { t } = useI18n();
  const title =
    branding?.displayName ||
    institution?.frontTitle ||
    institution?.name ||
    institution?.fullName ||
    t('app.name');
  const logo = branding?.logoUrl || institution?.logo;

  return (
    <div className="flex min-w-0 items-center gap-3">
      {logo ? (
        <img src={logo} alt="" className="size-10 rounded-lg object-contain" />
      ) : (
        <img src={brandLogo} alt="" className="size-10 object-contain" />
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
