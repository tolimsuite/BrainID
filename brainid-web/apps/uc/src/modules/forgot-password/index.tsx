import { AuthShell } from '../../components/auth-shell';
import { useI18n } from '../../i18n';
import { ForgotPasswordForm } from './components/forgot-password-form';
import { useForgotPassword } from './hooks/use-forgot-password';

export function ForgotPasswordPage() {
  const { t } = useI18n();
  const form = useForgotPassword();

  return (
    <AuthShell>
      <h1 className="text-lg font-semibold">{t('forgot.title')}</h1>
      <ForgotPasswordForm form={form} />
    </AuthShell>
  );
}
