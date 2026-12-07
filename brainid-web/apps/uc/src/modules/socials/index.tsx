import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { SocialsCard } from './components/socials-card';
import { useSocialBindings } from './hooks/use-social-bindings';
import { providerLabel } from './model';

export function SocialsPage() {
  const { t } = useI18n();
  const socials = useSocialBindings();

  return (
    <UcShell>
      <SocialsCard
        socials={socials.socials}
        busy={socials.busy}
        loadFailed={socials.loadFailed}
        onBind={(provider) => void socials.bind(provider)}
        onUnbind={socials.setUnbinding}
        onRetry={socials.retry}
      />

      <ConfirmDialog
        open={socials.unbinding !== null}
        title={t('socials.unbind')}
        description={
          socials.unbinding
            ? t('socials.unbindConfirm', {
                provider: providerLabel(socials.unbinding.provider, t),
                account: socials.unbinding.account
              })
            : undefined
        }
        confirmLabel={t('socials.unbind')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => socials.unbinding && void socials.unbind(socials.unbinding.id)}
        onOpenChange={(open) => !open && socials.setUnbinding(null)}
      />
    </UcShell>
  );
}
