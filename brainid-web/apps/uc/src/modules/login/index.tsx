import { AuthShell } from '../../components/auth-shell';
import { LoginStatus } from './components/login-status';
import { useLoginRedirect } from './hooks/use-login-redirect';

export function LoginPage() {
  const { oauthLoginUrl } = useLoginRedirect();

  return (
    <AuthShell>
      <LoginStatus oauthLoginUrl={oauthLoginUrl} />
    </AuthShell>
  );
}
