export type RangeType = 'today' | 'week' | 'month' | 'year';

function pad(value: number): string {
  return value < 10 ? `0${value}` : String(value);
}

export function formatDateTime(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

export function getTimeDistance(type: RangeType): [string, string] {
  const now = new Date();
  const oneDay = 24 * 60 * 60 * 1000;
  const start = new Date(now);
  start.setHours(0, 0, 0, 0);

  if (type === 'today') {
    return [formatDateTime(start), formatDateTime(new Date(start.getTime() + oneDay - 1000))];
  }
  if (type === 'week') {
    const begin = new Date(start);
    begin.setDate(begin.getDate() - 6);
    const end = new Date(start);
    end.setDate(end.getDate() + 1);
    return [formatDateTime(begin), formatDateTime(new Date(end.getTime() - 1000))];
  }
  if (type === 'month') {
    const begin = new Date(now.getFullYear(), now.getMonth(), 1);
    const end = new Date(now.getFullYear(), now.getMonth() + 1, 1);
    return [formatDateTime(begin), formatDateTime(new Date(end.getTime() - 1000))];
  }
  const begin = new Date(now.getFullYear(), 0, 1);
  const end = new Date(now.getFullYear() + 1, 0, 1);
  return [formatDateTime(begin), formatDateTime(new Date(end.getTime() - 1000))];
}
