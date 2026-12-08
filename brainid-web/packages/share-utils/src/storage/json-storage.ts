export interface StorageLike {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export interface JsonStorage {
  get<T>(key: string): T | null;
  set<T>(key: string, value: T): void;
  remove(key: string): void;
}

export function createJsonStorage(storage: StorageLike): JsonStorage {
  return {
    get<T>(key: string): T | null {
      const raw = storage.getItem(key);
      if (raw === null) {
        return null;
      }
      try {
        return JSON.parse(raw) as T;
      } catch {
        return null;
      }
    },
    set<T>(key: string, value: T): void {
      storage.setItem(key, JSON.stringify(value));
    },
    remove(key: string): void {
      storage.removeItem(key);
    }
  };
}
