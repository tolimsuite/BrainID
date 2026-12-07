import { KeyRoundIcon, RotateCwIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface SigningKeysToolbarProps {
  onRotate: () => void;
  onShowJwks: () => void;
}

export function SigningKeysToolbar({ onRotate, onShowJwks }: SigningKeysToolbarProps) {
  const { t } = useI18n();

  return (
    <>
      <Button type="button" variant="outline" size="sm" onClick={onRotate}>
        <RotateCwIcon className="size-3.5" />
        {t('signingKeys.rotate')}
      </Button>
      <Button type="button" variant="outline" size="sm" onClick={onShowJwks}>
        <KeyRoundIcon className="size-3.5" />
        {t('signingKeys.jwks')}
      </Button>
    </>
  );
}
