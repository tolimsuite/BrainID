import { useEffect, useMemo } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

export function useErrorDescription(code: string, message: string | undefined) {
  const { t } = useI18n();

  const description = useMemo(() => {
    const override = message?.trim();
    if (override) {
      return override;
    }
    const descriptions: Record<string, string> = {
      '400': t('error.badRequest'),
      '401': t('error.unauthorized'),
      '403': t('error.forbidden'),
      '404': t('error.notFound'),
      '500': t('error.server'),
      '503': t('error.unavailable')
    };
    return descriptions[code] ?? t('error.unknown');
  }, [code, message, t]);

  useEffect(() => {
    toast.error(description, { id: 'oauth-error' });
  }, [description]);

  return description;
}
