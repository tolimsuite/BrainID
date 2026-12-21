import { useTranslation } from '@brainid/site-i18n/react';
import type { ReactElement } from 'react';

import { ErrorCard } from './components/error-card';

export interface ErrorPageProps {
  code?: string;
  description?: string;
}

export const ErrorPage = ({ code, description }: ErrorPageProps): ReactElement => {
  const t = useTranslation();

  return (
    <ErrorCard
      status="error"
      title={t('error.title')}
      description={description ?? t('error.description')}
      code={code}
    />
  );
};

export const NotFoundPage = (): ReactElement => {
  const t = useTranslation();

  return (
    <ErrorCard
      status="404"
      title={t('error.notFoundTitle')}
      description={t('error.notFoundDescription')}
    />
  );
};

export const ForbiddenPage = (): ReactElement => {
  const t = useTranslation();

  return (
    <ErrorCard
      status="403"
      title={t('error.forbiddenTitle')}
      description={t('error.forbiddenDescription')}
    />
  );
};

export const GeneralErrorPage = (): ReactElement => {
  const t = useTranslation();

  return (
    <ErrorCard
      status="error"
      title={t('error.generalTitle')}
      description={t('error.generalDescription')}
    />
  );
};

export * from './components/error-card';
