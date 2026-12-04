const SOCIAL_LOGIN_SEARCH_KEY = 'brainid.login.social-search';

export function rememberSocialLoginSearch(search: string): void {
  if (search) {
    sessionStorage.setItem(SOCIAL_LOGIN_SEARCH_KEY, search);
    return;
  }
  sessionStorage.removeItem(SOCIAL_LOGIN_SEARCH_KEY);
}

export function takeSocialLoginSearch(): string | undefined {
  const search = sessionStorage.getItem(SOCIAL_LOGIN_SEARCH_KEY) ?? undefined;
  sessionStorage.removeItem(SOCIAL_LOGIN_SEARCH_KEY);
  return search;
}
