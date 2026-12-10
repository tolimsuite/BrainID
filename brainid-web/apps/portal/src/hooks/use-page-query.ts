import { getPageQuery } from '../utils';

export function usePageQuery(): Record<string, string> {
  return getPageQuery();
}

export function useRedirectUri(): string | undefined {
  const value = getPageQuery().redirect_uri;
  return value ? value : undefined;
}
