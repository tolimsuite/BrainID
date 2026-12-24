import dayjs from 'dayjs';

export function toEventTimeRange(eventTime: unknown): [string, string] | undefined {
  if (!Array.isArray(eventTime) || eventTime.length !== 2) {
    return undefined;
  }
  return [
    dayjs(eventTime[0] as never).toISOString(),
    dayjs(eventTime[1] as never).toISOString()
  ];
}
