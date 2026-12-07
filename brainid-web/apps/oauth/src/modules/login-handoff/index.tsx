import { getRouteApi } from '@tanstack/react-router';

import { HandoffStatus } from './components/handoff-status';
import { useLoginHandoff } from './hooks/use-login-handoff';

const handoffRouteApi = getRouteApi('/login/handoff');

export function LoginHandoffPage() {
  const { target = '', reason, audience } = handoffRouteApi.useSearch();
  const { forbidden, retrying, retry, backToLogin } = useLoginHandoff({
    target,
    reason,
    audience
  });

  return (
    <HandoffStatus
      forbidden={forbidden}
      retrying={retrying}
      onRetry={() => void retry()}
      onBack={backToLogin}
    />
  );
}
