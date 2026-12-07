import { Button, Field, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';

type MfaDisablePanelProps = {
  password: string;
  busy: boolean;
  onPasswordChange: (value: string) => void;
  onRequestDisable: () => void;
};

export function MfaDisablePanel({
  password,
  busy,
  onPasswordChange,
  onRequestDisable
}: MfaDisablePanelProps) {
  const { t } = useI18n();

  return (
    <FieldGroup className="max-w-sm">
      <Field>
        <FieldLabel htmlFor="mfa-reauth-password">{t('mfa.password')}</FieldLabel>
        <Input
          id="mfa-reauth-password"
          type="password"
          autoComplete="current-password"
          className={brandInputClass}
          value={password}
          onChange={(event) => onPasswordChange(event.target.value)}
        />
      </Field>
      <Button
        type="button"
        variant="destructive-solid"
        disabled={busy || password.length === 0}
        onClick={onRequestDisable}
      >
        {t('mfa.disable')}
      </Button>
    </FieldGroup>
  );
}
