export function omit<T extends object, K extends keyof T>(
  source: T,
  ...keys: K[]
): Omit<T, K> {
  const result: Partial<T> = { ...source };
  for (const key of keys) {
    delete result[key];
  }
  return result as Omit<T, K>;
}
