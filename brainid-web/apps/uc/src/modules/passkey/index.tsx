import { PlusIcon } from 'lucide-react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { PasskeyList } from './components/passkey-list';
import { RenamePasskeyDialog } from './components/rename-passkey-dialog';
import { usePasskeys } from './hooks/use-passkeys';

export function PasskeyPage() {
  const { t } = useI18n();
  const {
    passkeys,
    disabled,
    busy,
    renaming,
    renameValue,
    deleting,
    loadFailed,
    retry,
    setRenaming,
    setRenameValue,
    setDeleting,
    register,
    startRename,
    submitRename,
    confirmRemove
  } = usePasskeys();

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('passkey.title')}</h1>
          <CardDescription>{t('passkey.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('passkey.loadFailed')}</span>
              <Button type="button" variant="outline" size="sm" onClick={retry}>
                {t('common.retry')}
              </Button>
            </div>
          ) : disabled ? (
            <p className="text-sm text-muted-foreground">{t('passkey.disabled')}</p>
          ) : !passkeys ? (
            <Skeleton className="h-16 w-full" />
          ) : passkeys.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('passkey.empty')}</p>
          ) : (
            <PasskeyList passkeys={passkeys} onRename={startRename} onDelete={setDeleting} />
          )}
          {!disabled ? (
            <Button type="button" variant="brand" disabled={busy} onClick={() => void register()}>
              <PlusIcon className="size-4" aria-hidden />
              {t('passkey.add')}
            </Button>
          ) : null}
        </CardContent>
      </Card>

      <RenamePasskeyDialog
        passkey={renaming}
        value={renameValue}
        onValueChange={setRenameValue}
        onClose={() => setRenaming(null)}
        onSubmit={() => void submitRename()}
      />

      <ConfirmDialog
        open={deleting !== null}
        title={t('passkey.delete')}
        description={deleting?.displayName ?? deleting?.credentialId}
        confirmLabel={t('passkey.delete')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void confirmRemove()}
        onOpenChange={(open) => !open && setDeleting(null)}
      />
    </UcShell>
  );
}
