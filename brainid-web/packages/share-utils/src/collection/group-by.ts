export function groupBy<T, K extends PropertyKey>(
  items: readonly T[],
  key: (item: T) => K
): Record<K, T[]> {
  const result = {} as Record<K, T[]>;
  for (const item of items) {
    const group = key(item);
    result[group] ??= [];
    result[group].push(item);
  }
  return result;
}
