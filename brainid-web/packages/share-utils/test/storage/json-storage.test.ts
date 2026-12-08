import { describe, expect, it } from 'vitest';

import { createJsonStorage, type StorageLike } from '../../src/storage/json-storage';

function createStorage(): StorageLike {
  const values = new Map<string, string>();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => {
      values.set(key, value);
    },
    removeItem: (key) => {
      values.delete(key);
    }
  };
}

describe('createJsonStorage', () => {
  it('reads and writes JSON values', () => {
    const storage = createJsonStorage(createStorage());

    storage.set('user', { id: '1' });

    expect(storage.get<{ id: string }>('user')).toEqual({ id: '1' });
  });

  it('returns null for missing or corrupt values', () => {
    const storageLike = createStorage();
    const storage = createJsonStorage(storageLike);

    expect(storage.get('missing')).toBeNull();
    storageLike.setItem('corrupt', '{');
    expect(storage.get('corrupt')).toBeNull();
  });

  it('removes values', () => {
    const storage = createJsonStorage(createStorage());
    storage.set('user', { id: '1' });

    storage.remove('user');

    expect(storage.get('user')).toBeNull();
  });
});
