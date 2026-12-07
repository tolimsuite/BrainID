import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { Brand } from '../../components/brand';
import { LocaleButton } from '../../components/locale-button';
import { ErrorStatus } from './components/error-status';
import { useErrorDescription } from './hooks/use-error-description';

const errorRouteApi = getRouteApi('/error');

export function ErrorPage() {
  const { code = '500', message } = errorRouteApi.useSearch();
  const navigate = useNavigate();
  const description = useErrorDescription(code, message);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 items-center justify-center px-6 pb-20">
        <ErrorStatus
          code={code}
          description={description}
          onBack={() => void navigate({ to: '/', replace: true })}
        />
      </main>
    </div>
  );
}
