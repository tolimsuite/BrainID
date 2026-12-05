export type UcSearch = Record<string, string>;

export function looseSearch(search: Record<string, unknown>): UcSearch {
  return search as UcSearch;
}

export function parseSearch(searchStr: string): UcSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

export function stringifySearch(search: UcSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}
