import {
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input
} from '@brainid/share-ui';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { PasskeyView } from '../../../utils/uc-api';

type RenamePasskeyDialogProps = {
  passkey: PasskeyView | null;
  value: string;
  onValueChange: (value: string) => void;
  onClose: () => void;
  onSubmit: () => void;
};

export function RenamePasskeyDialog({
  passkey,
  value,
  onValueChange,
  onClose,
  onSubmit
}: RenamePasskeyDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={passkey !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-sm">
        <DialogHeader>
          <DialogTitle>{t('passkey.rename')}</DialogTitle>
        </DialogHeader>
        <Input
          value={value}
          onChange={(event) => onValueChange(event.target.value)}
          maxLength={100}
          autoFocus
          className={brandInputClass}
        />
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button type="button" disabled={!value.trim()} onClick={onSubmit}>
            {t('common.save')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
