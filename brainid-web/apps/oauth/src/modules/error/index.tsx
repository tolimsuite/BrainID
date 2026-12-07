import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { ErrorStatus } from './components/error-status';
import { useErrorDescription } from './hooks/use-error-description';

const errorRouteApi = getRouteApi('/error');

export function ErrorPage() {
  const { code = '500', message } = errorRouteApi.useSearch();
  const navigate = useNavigate();
  const description = useErrorDescription(code, message);

  return (
    <ErrorStatus
      code={code}
      description={description}
      onBack={() => navigate({ to: '/login', replace: true })}
    />
  );
}
