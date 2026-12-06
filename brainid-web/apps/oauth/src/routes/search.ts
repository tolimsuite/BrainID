export type SsoSearch = Record<string, string>;

export function looseSearch(search: Record<string, unknown>): SsoSearch {
  return search as SsoSearch;
}

export function parseSearch(searchStr: string): SsoSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

export function stringifySearch(search: SsoSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}
