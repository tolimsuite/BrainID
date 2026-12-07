import {
  Button,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  PasswordInput
} from '@brainid/share-ui';

import { FormAlert } from '../../../components/form-alert';
import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { AppPasswordStatus } from '../../../utils/uc-api';
import { useAppPasswordForm } from '../hooks/use-app-password-form';

type AppPasswordFormProps = {
  applyStatus: (status: AppPasswordStatus) => void;
};

export function AppPasswordForm({ applyStatus }: AppPasswordFormProps) {
  const { t } = useI18n();
  const { form, formError, saving, update, submit } = useAppPasswordForm({ applyStatus });

  return (
    <form onSubmit={submit} className="space-y-4" aria-busy={saving}>
      {formError ? <FormAlert message={formError} /> : null}
      <FieldGroup className="max-w-md gap-4">
        <Field>
          <FieldLabel htmlFor="app-password-old">{t('appPassword.oldPassword')}</FieldLabel>
          <PasswordInput
            id="app-password-old"
            className={brandInputClass}
            autoComplete="current-password"
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={form.oldPassword}
            onChange={(event) => update('oldPassword', event.target.value)}
            required
          />
          <FieldDescription>{t('appPassword.oldPasswordHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="app-password-new">{t('appPassword.newPassword')}</FieldLabel>
          <PasswordInput
            id="app-password-new"
            className={brandInputClass}
            autoComplete="new-password"
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={form.newPassword}
            onChange={(event) => update('newPassword', event.target.value)}
            required
            minLength={6}
            maxLength={128}
          />
          <FieldDescription>{t('appPassword.passwordHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="app-password-confirm">{t('appPassword.confirmPassword')}</FieldLabel>
          <PasswordInput
            id="app-password-confirm"
            className={brandInputClass}
            autoComplete="new-password"
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={form.confirmPassword}
            onChange={(event) => update('confirmPassword', event.target.value)}
            required
            minLength={6}
            maxLength={128}
          />
        </Field>
      </FieldGroup>
      <Button type="submit" variant="brand" disabled={saving}>
        {t('appPassword.save')}
      </Button>
    </form>
  );
}
