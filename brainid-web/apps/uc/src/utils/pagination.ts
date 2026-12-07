export function totalPagesFor(total: number, size: number): number {
  return Math.max(1, Math.ceil(total / size));
}
