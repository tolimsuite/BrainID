import { axiosInstance } from '@brainid/api-client';
import { installUnauthorizedHandler } from '@brainid/site-authentication';
import { history } from '@@/core/history';
import { useEffect } from 'react';

import { getPageQuery } from '../utils';
import { isPublicPath } from '../utils/redirect';

const IGNORED_URLS = [
  '/login',
  '/public_secret',
  '/session/current_user',
  '/session/current_status'
];

export function useUnauthorizedRedirect(): void {
  useEffect(() => {
    return installUnauthorizedHandler(axiosInstance, {
      isIgnoredUrl: (url) => !url || IGNORED_URLS.some((part) => url.includes(part)),
      onUnauthorized: () => {
        const { pathname, href } = window.location;
        // An identity-provider callback keeps the intended redirect_uri on the url.
        if (isPublicPath(pathname) || getPageQuery().redirect_uri) {
          return;
        }
        const origin = `${window.location.protocol}//${window.location.host}/`;
        const search = href === origin ? '' : `?redirect_uri=${encodeURIComponent(href)}`;
        history.push(`/session-expired${search}`);
      }
    });
  }, []);
}
