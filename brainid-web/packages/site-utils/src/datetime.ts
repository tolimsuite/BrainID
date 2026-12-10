function pad(value: number): string {
  return value.toString().padStart(2, '0');
}

export function getTimeFromDateTime(value: string): string | null {
  const match = value.match(/(?:\d{4}-\d{2}-\d{2} )?(\d{1,2}):(\d{1,2}):(\d{1,2})/);
  if (!match) {
    return null;
  }
  return `${pad(Number(match[1]))}:${pad(Number(match[2]))}:${pad(Number(match[3]))}`;
}
