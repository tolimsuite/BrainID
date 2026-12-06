export type OAuthSearch = Record<string, string>;

export function looseSearch(search: Record<string, unknown>): OAuthSearch {
  return search as OAuthSearch;
}

export function parseSearch(searchStr: string): OAuthSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

export function stringifySearch(search: OAuthSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}
