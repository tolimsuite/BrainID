import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useJwksDialog } from '../hooks/use-jwks-dialog';
import { useRotateKeyDialog } from '../hooks/use-rotate-key-dialog';
import { useSigningKeys } from '../hooks/use-signing-keys';
import { JwksDialog } from './jwks-dialog';
import { RotateKeyDialog } from './rotate-key-dialog';
import { SigningKeysTable } from './signing-keys-table';

export function SigningKeysPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const keys = useSigningKeys();
  const rotate = useRotateKeyDialog(keys.refresh);
  const jwks = useJwksDialog();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('signingKeys.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('signingKeys.description')}</p>
      </header>

      <SigningKeysTable
        refreshKey={keys.refreshKey}
        onRotate={rotate.openDialog}
        onShowJwks={jwks.openDialog}
        onActivate={(row) => void keys.activate(row)}
        onRetire={(row) => void keys.retire(row)}
      />

      <RotateKeyDialog
        open={rotate.open}
        form={rotate.form}
        rotating={rotate.rotating}
        onOpenChange={rotate.handleOpenChange}
        onFormChange={rotate.updateForm}
        onSubmit={rotate.submit}
        onClose={rotate.closeDialog}
      />

      <JwksDialog
        open={jwks.open}
        purpose={jwks.purpose}
        content={jwks.content}
        loading={jwks.loading}
        onOpenChange={jwks.setOpen}
        onPurposeChange={jwks.changePurpose}
        onRefresh={jwks.refresh}
        onClose={() => jwks.setOpen(false)}
      />
    </div>
  );
}
