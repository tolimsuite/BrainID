import { Card, CardContent, CardDescription, CardHeader } from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { PasswordForm } from './components/password-form';
import { PasswordSuccess } from './components/password-success';
import { usePasswordChange } from './hooks/use-password-change';

export function PasswordPage() {
  const { t } = useI18n();
  const form = usePasswordChange();

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('password.title')}</h1>
          <CardDescription>{t('password.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          {form.changed ? (
            <PasswordSuccess onBack={() => window.location.assign('/login')} />
          ) : (
            <PasswordForm form={form} />
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}
