import type { Sort } from '@brainid/api-client';

export type TableSortOrder = 'ascend' | 'descend' | null;

export type TableSort = Record<string, TableSortOrder | undefined>;

export function toApiSorts(sort?: TableSort): Sort[] | undefined {
  if (!sort) {
    return undefined;
  }
  const sorts = Object.entries(sort)
    .filter(([, order]) => order === 'ascend' || order === 'descend')
    .map(([sorter, order]) => ({ sorter, asc: order === 'ascend' }));
  return sorts.length > 0 ? sorts : undefined;
}
