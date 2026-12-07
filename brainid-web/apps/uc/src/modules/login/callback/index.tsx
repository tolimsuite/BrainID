import { getRouteApi } from '@tanstack/react-router';

import { AuthShell } from '../../../components/auth-shell';
import { CallbackStatus } from './components/callback-status';
import { useLoginCallback } from './hooks/use-login-callback';

const callbackRouteApi = getRouteApi('/login/callback');

export function LoginCallbackPage() {
  const { congress } = callbackRouteApi.useSearch();
  const { failed, reason, retry, logout } = useLoginCallback(congress);

  return (
    <AuthShell>
      <CallbackStatus failed={failed} reason={reason} onRetry={retry} onLogout={logout} />
    </AuthShell>
  );
}
