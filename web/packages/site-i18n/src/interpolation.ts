import type { MessageParams } from './types';

const PLACEHOLDER = /\{([^{}]+)\}/g;

export function interpolate(template: string, params?: MessageParams): string {
  if (!params) {
    return template;
  }
  return template.replace(PLACEHOLDER, (match, name: string) => {
    const value = params[name];
    return value === null || value === undefined ? match : String(value);
  });
}
