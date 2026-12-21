import { axiosInstance } from '@brainid/api-client';
import { installUnauthorizedHandler } from '@brainid/site-authentication';
import { useEffect } from 'react';

const IGNORED_URLS = ['/public_secret', '/session/current_user', '/session/current_status'];

export function useUnauthorizedRedirect(): void {
  useEffect(() => {
    return installUnauthorizedHandler(axiosInstance, {
      isIgnoredUrl: (url) => !url || IGNORED_URLS.some((part) => url.includes(part)),
      onUnauthorized: () => {
        window.location.assign('/oauth2/authorization/portal');
      },
      onForbidden: () => {
        window.location.assign('/403');
      }
    });
  }, []);
}
