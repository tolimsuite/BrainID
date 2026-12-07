import type { FormEvent } from 'react';

import { Button, Field, FieldDescription, FieldLabel, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

type ProtectedAppsFormProps = {
  value: string;
  saving: boolean;
  onChange: (value: string) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
};

export function ProtectedAppsForm({ value, saving, onChange, onSubmit }: ProtectedAppsFormProps) {
  const { t } = useI18n();

  return (
    <form onSubmit={onSubmit} className="space-y-4" aria-busy={saving}>
      <Field>
        <FieldLabel htmlFor="app-password-protected">{t('appPassword.protectedApps')}</FieldLabel>
        <Textarea
          id="app-password-protected"
          rows={4}
          value={value}
          placeholder={'app-id-1\napp-id-2'}
          onChange={(event) => onChange(event.target.value)}
        />
        <FieldDescription>{t('appPassword.protectedHint')}</FieldDescription>
      </Field>
      <Button type="submit" variant="brand" disabled={saving}>
        {t('common.save')}
      </Button>
    </form>
  );
}
