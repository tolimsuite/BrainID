const DEV_MANAGEMENT_CONSOLE_URL = 'http://localhost:4201';

export function managementConsoleUrl(): string {
  const configured = (import.meta.env.VITE_MGPT_URL ?? '').trim();
  const value = configured || (import.meta.env.DEV ? DEV_MANAGEMENT_CONSOLE_URL : '');
  if (!value) {
    throw new Error('VITE_MGPT_URL is not configured');
  }
  return value;
}
