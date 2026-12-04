export type PortalSearch = Record<string, string>;

export function looseSearch(search: Record<string, unknown>): PortalSearch {
  return search as PortalSearch;
}

export function parseSearch(searchStr: string): PortalSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

export function stringifySearch(search: PortalSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}
