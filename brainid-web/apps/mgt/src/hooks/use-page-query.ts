import { getPageQuery } from '../utils';

export function useRedirectUri(): string | undefined {
  const value = getPageQuery().redirect_uri;
  return value ? value : undefined;
}

export function useLoginRedirect(): string | undefined {
  const value = getPageQuery().redirect;
  return value ? value : undefined;
}
