import { KeyRoundIcon, PencilIcon, Trash2Icon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { PasskeyView } from '../../../utils/uc-api';

type PasskeyListProps = {
  passkeys: PasskeyView[];
  onRename: (passkey: PasskeyView) => void;
  onDelete: (passkey: PasskeyView) => void;
};

export function PasskeyList({ passkeys, onRename, onDelete }: PasskeyListProps) {
  const { t } = useI18n();

  return (
    <ul className="divide-y divide-border rounded-lg border border-border">
      {passkeys.map((passkey) => (
        <li key={passkey.id} className="flex items-center justify-between gap-3 px-4 py-3">
          <div className="flex min-w-0 items-center gap-3">
            <KeyRoundIcon className="size-4 shrink-0 text-muted-foreground" aria-hidden />
            <div className="min-w-0">
              <p className="truncate text-sm font-medium">
                {passkey.displayName || passkey.credentialId}
              </p>
              <p className="truncate text-xs text-muted-foreground">
                {passkey.deviceType ?? '—'}
                {passkey.lastUsedDate ? ` · ${passkey.lastUsedDate}` : ''}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-1">
            <Button
              type="button"
              variant="ghost"
              size="sm"
              aria-label={t('passkey.rename')}
              onClick={() => onRename(passkey)}
            >
              <PencilIcon className="size-4" aria-hidden />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              aria-label={t('passkey.delete')}
              onClick={() => onDelete(passkey)}
            >
              <Trash2Icon className="size-4" aria-hidden />
            </Button>
          </div>
        </li>
      ))}
    </ul>
  );
}
