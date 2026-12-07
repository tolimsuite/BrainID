import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

type PasswordSuccessProps = {
  onBack: () => void;
};

export function PasswordSuccess({ onBack }: PasswordSuccessProps) {
  const { t } = useI18n();

  return (
    <div className="space-y-4">
      <p role="status" aria-live="polite" className="text-sm text-success">
        {t('password.success')}
      </p>
      <Button type="button" variant="brand" onClick={onBack}>
        {t('password.backToLogin')}
      </Button>
    </div>
  );
}
