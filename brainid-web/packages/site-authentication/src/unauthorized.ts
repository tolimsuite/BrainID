import type { AxiosError, AxiosInstance } from 'axios';

export interface UnauthorizedHandlerOptions {
  onUnauthorized: (error: AxiosError) => void;
  isIgnoredUrl?: (url: string | undefined) => boolean;
}

function defaultIsIgnoredUrl(url: string | undefined): boolean {
  if (!url) {
    return false;
  }
  return url.includes('/login') || url.includes('/public_secret');
}

export function installUnauthorizedHandler(
  axios: AxiosInstance,
  options: UnauthorizedHandlerOptions
): () => void {
  const isIgnoredUrl = options.isIgnoredUrl ?? defaultIsIgnoredUrl;
  const interceptorId = axios.interceptors.response.use(undefined, (error: AxiosError) => {
    if (error.response?.status === 401 && !isIgnoredUrl(error.config?.url)) {
      options.onUnauthorized(error);
    }
    return Promise.reject(error);
  });
  return () => {
    axios.interceptors.response.eject(interceptorId);
  };
}
