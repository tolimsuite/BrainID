import type { InstitutionSummary } from '@brainid/authentication';
import { Button, Skeleton } from '@brainid/share-ui';
import { Loader2Icon } from 'lucide-react';

import { LoginLayout } from '../../../components/login-layout';
import { useI18n } from '../../../i18n';
import type { LoginBranding } from '../../../utils/branding';

type BrandingProps = {
  branding: LoginBranding | null;
};

export function MagicTokenFallback({
  branding,
  consumeTarget
}: BrandingProps & { consumeTarget: string }) {
  const { t } = useI18n();

  return (
    <LoginLayout branding={branding}>
      <div className="flex flex-col items-center gap-3 p-8 text-center">
        <Loader2Icon className="size-6 animate-spin text-muted-foreground" aria-hidden />
        <h1 className="text-xl font-semibold">{t('login.magicTokenTitle')}</h1>
        <p className="text-sm text-muted-foreground">{t('login.magicTokenHint')}</p>
        <Button
          type="button"
          variant="outline"
          onClick={() => window.location.assign(consumeTarget)}
        >
          {t('login.magicTokenContinue')}
        </Button>
      </div>
    </LoginLayout>
  );
}

export function QrSuccessFallback({ branding }: BrandingProps) {
  const { t } = useI18n();

  return (
    <LoginLayout branding={branding}>
      <div className="space-y-2 p-8 text-center">
        <h1 className="text-xl font-semibold">{t('login.qrSuccessTitle')}</h1>
        <p className="text-sm text-muted-foreground">{t('login.qrSuccessHint')}</p>
      </div>
    </LoginLayout>
  );
}

type LoginLoadingFallbackProps = BrandingProps & {
  institution?: InstitutionSummary;
  label?: string;
};

export function LoginLoadingFallback({ institution, branding, label }: LoginLoadingFallbackProps) {
  const { t } = useI18n();

  return (
    <LoginLayout institution={institution} branding={branding}>
      <div className="grid gap-8 p-8 md:grid-cols-[200px_1fr]">
        <Skeleton className="hidden h-72 rounded-xl md:block" />
        <div className="space-y-4">
          <p className="text-sm text-muted-foreground">{label ?? t('login.loading')}</p>
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      </div>
    </LoginLayout>
  );
}
