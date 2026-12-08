export function truncate(value: string, maxLength: number, suffix = '...'): string {
  if (maxLength <= 0) {
    return '';
  }
  if (value.length <= maxLength) {
    return value;
  }
  if (suffix.length >= maxLength) {
    return value.slice(0, maxLength);
  }
  return value.slice(0, maxLength - suffix.length) + suffix;
}
