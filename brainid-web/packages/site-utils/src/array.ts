export function removeDuplicate<T>(items: readonly T[]): T[] {
  return [...new Set(items)];
}
