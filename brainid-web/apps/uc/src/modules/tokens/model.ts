export type TokenFormValues = {
  name: string;
  scopes: string;
  expiresInDays: string;
};

export const emptyTokenForm: TokenFormValues = { name: '', scopes: '', expiresInDays: '' };

export const TOKEN_PAGE_SIZE = 50;

export const TOKEN_SEARCH_DEBOUNCE_MS = 300;

export type TokenStatusFilter = 'ALL' | 'ACTIVE' | 'REVOKED';

export type TokenFilters = {
  q: string;
  status: TokenStatusFilter;
};

export const emptyTokenFilters: TokenFilters = { q: '', status: 'ALL' };
