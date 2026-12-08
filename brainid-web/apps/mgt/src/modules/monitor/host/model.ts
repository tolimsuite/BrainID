export function heapPercent(heapUsed: number, heapMax: number): number {
  return heapMax <= 0 ? 0 : Math.min((heapUsed / heapMax) * 100, 100);
}