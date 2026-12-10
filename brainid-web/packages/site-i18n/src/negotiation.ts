import { matchSupportedLocale } from './locale';
import type { Locale } from './types';

interface WeightedTag {
  tag: string;
  weight: number;
}

export function parseAcceptLanguage(header: string | null | undefined): string[] {
  if (!header) {
    return [];
  }
  const entries: WeightedTag[] = [];
  for (const part of header.split(',')) {
    const [rawTag, ...params] = part.split(';');
    const tag = rawTag?.trim();
    if (!tag) {
      continue;
    }
    let weight = 1;
    for (const param of params) {
      const [name, value] = param.trim().split('=');
      if (name === 'q' && value !== undefined) {
        const parsed = Number.parseFloat(value);
        weight = Number.isNaN(parsed) ? 0 : parsed;
      }
    }
    entries.push({ tag, weight });
  }
  return entries
    .filter((entry) => entry.weight > 0)
    .sort((a, b) => b.weight - a.weight)
    .map((entry) => entry.tag);
}

export interface ServerLocaleOptions {
  cookieLocale?: string | null;
  acceptLanguage?: string | null;
  supportedLocales: readonly Locale[];
  fallback: Locale;
}

export function resolveServerLocale(options: ServerLocaleOptions): Locale {
  const { cookieLocale, acceptLanguage, supportedLocales, fallback } = options;
  if (cookieLocale && supportedLocales.includes(cookieLocale)) {
    return cookieLocale;
  }
  return matchSupportedLocale(parseAcceptLanguage(acceptLanguage), supportedLocales, fallback);
}
