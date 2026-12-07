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
import type { PasswordFormController } from '../hooks/use-password-change';

type PasswordFormProps = {
  form: PasswordFormController;
};

export function PasswordForm({ form }: PasswordFormProps) {
  const { t } = useI18n();
  const {
    oldPassword,
    newPassword,
    confirmPassword,
    saving,
    formError,
    setOldPassword,
    setNewPassword,
    setConfirmPassword,
    setFormError,
    submit
  } = form;

  return (
    <form onSubmit={submit} className="space-y-6">
      {formError ? <FormAlert message={formError} /> : null}
      <FieldGroup className="max-w-md space-y-4">
        <Field>
          <FieldLabel htmlFor="password-old">{t('password.oldPassword')}</FieldLabel>
          <PasswordInput
            id="password-old"
            autoComplete="current-password"
            className={brandInputClass}
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={oldPassword}
            onChange={(event) => {
              setOldPassword(event.target.value);
              setFormError('');
            }}
            required
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="password-new">{t('password.newPassword')}</FieldLabel>
          <PasswordInput
            id="password-new"
            autoComplete="new-password"
            className={brandInputClass}
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={newPassword}
            onChange={(event) => {
              setNewPassword(event.target.value);
              setFormError('');
            }}
            required
            minLength={8}
          />
          <FieldDescription>{t('password.description')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="password-confirm">{t('password.confirmPassword')}</FieldLabel>
          <PasswordInput
            id="password-confirm"
            autoComplete="new-password"
            className={brandInputClass}
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={confirmPassword}
            onChange={(event) => {
              setConfirmPassword(event.target.value);
              setFormError('');
            }}
            required
            minLength={8}
          />
        </Field>
      </FieldGroup>
      <Button type="submit" variant="brand" disabled={saving}>
        {t('password.submit')}
      </Button>
    </form>
  );
}
