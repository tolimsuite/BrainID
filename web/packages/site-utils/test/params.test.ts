import { describe, expect, it } from 'vitest';

import { filterParamConverter, jsonToUrlParams, sortParamConverter } from '../src/params';

describe('jsonToUrlParams', () => {
  it('encodes keys and values', () => {
    expect(jsonToUrlParams({ name: 'a b', page: 2, active: true })).toBe(
      'name=a%20b&page=2&active=true'
    );
  });

  it('returns an empty string for no params', () => {
    expect(jsonToUrlParams({})).toBe('');
  });
});

describe('sortParamConverter', () => {
  it('converts table sorters into indexed sort params', () => {
    expect(sortParamConverter({ username: 'ascend', createdAt: 'descend' })).toEqual({
      'sorts[0].sorter': 'username',
      'sorts[0].asc': true,
      'sorts[1].sorter': 'createdAt',
      'sorts[1].asc': false
    });
  });

  it('returns an empty object without sorters', () => {
    expect(sortParamConverter(undefined)).toEqual({});
  });
});

describe('filterParamConverter', () => {
  it('converts table filters into indexed filter params', () => {
    expect(filterParamConverter({ status: ['enabled'], name: null })).toEqual({
      'filters[0].sorter': 'status',
      'filters[0].value': 'enabled',
      'filters[1].sorter': 'name'
    });
    expect(filterParamConverter({ level: [1, 2] })).toEqual({
      'filters[0].sorter': 'level',
      'filters[0].value': '1,2'
    });
    expect(filterParamConverter({ status: [] })).toEqual({ 'filters[0].sorter': 'status' });
  });
});
