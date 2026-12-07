import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { TrustStatus } from './components/trust-status';
import { useTrustLogin } from './hooks/use-trust-login';

const trustRouteApi = getRouteApi('/login/trust');

export function TrustPage() {
  const { ticket = '' } = trustRouteApi.useSearch();
  const navigate = useNavigate();
  const failed = useTrustLogin(ticket);

  return <TrustStatus failed={failed} onBack={() => navigate({ to: '/login', replace: true })} />;
}
