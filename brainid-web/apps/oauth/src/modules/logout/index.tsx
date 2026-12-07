import { useNavigate } from '@tanstack/react-router';

import { LogoutStatusView } from './components/logout-status';
import { useLogout } from './hooks/use-logout';

export function LogoutPage() {
  const navigate = useNavigate();
  const { status, retry } = useLogout();

  return (
    <LogoutStatusView
      status={status}
      onRetry={retry}
      onBack={() => navigate({ to: '/login', replace: true })}
    />
  );
}
