export type ConsoleSearch = Record<string, string>;

export function looseSearch(search: Record<string, unknown>): ConsoleSearch {
  return search as ConsoleSearch;
}

export function parseSearch(searchStr: string): ConsoleSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

export function stringifySearch(search: ConsoleSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}
