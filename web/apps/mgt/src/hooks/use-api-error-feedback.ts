import { axiosInstance } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { App } from 'antd';
import type { AxiosError } from 'axios';
import { useEffect } from 'react';

interface ApiErrorBody {
  message?: string;
}

export function useApiErrorFeedback(): void {
  const { message } = App.useApp();
  const t = useTranslation();

  useEffect(() => {
    const interceptorId = axiosInstance.interceptors.response.use(
      (response) => response,
      (error: AxiosError<ApiErrorBody>) => {
        const status = error.response?.status;
        if (status !== 401 && status !== 403) {
          const content = error.response?.data?.message?.trim() || t('app.operation_failed');
          void message.error({ content, key: 'mgt-api-request-error' });
        }
        return Promise.reject(error);
      }
    );
    return () => {
      axiosInstance.interceptors.response.eject(interceptorId);
    };
  }, [message, t]);
}
