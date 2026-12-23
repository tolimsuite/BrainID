import { formatDate as formatDateValue } from './format';
import { interpolate } from './interpolation';
import { flattenMessages } from './messages';
import type { I18nOptions, Locale, MessageParams, Messages, MissingKeyHandler } from './types';

export class I18n {
  private readonly defaultLocale: Locale;
  private readonly fallbackLocale: Locale;
  private readonly loader?: I18nOptions['loader'];
  private readonly missingKey: MissingKeyHandler;
  private readonly messages = new Map<Locale, Messages>();
  private readonly listeners = new Set<(locale: Locale) => void>();
  private readonly loading = new Map<Locale, Promise<void>>();
  private currentLocale: Locale;

  constructor(options: I18nOptions) {
    this.defaultLocale = options.defaultLocale;
    this.fallbackLocale = options.fallbackLocale ?? options.defaultLocale;
    this.currentLocale = options.initialLocale ?? options.defaultLocale;
    this.loader = options.loader;
    this.missingKey = options.missingKey ?? ((key) => key);
    for (const [locale, tree] of Object.entries(options.messages ?? {})) {
      this.messages.set(locale, flattenMessages(tree));
    }
  }

  get locale(): Locale {
    return this.currentLocale;
  }

  get availableLocales(): Locale[] {
    return [...this.messages.keys()];
  }

  async init(): Promise<void> {
    await this.loadLocale(this.currentLocale);
    await this.loadLocale(this.defaultLocale);
    if (this.fallbackLocale !== this.defaultLocale) {
      await this.loadLocale(this.fallbackLocale);
    }
  }

  async setLocale(locale: Locale): Promise<void> {
    await this.loadLocale(locale);
    if (this.currentLocale === locale) {
      return;
    }
    this.currentLocale = locale;
    for (const listener of this.listeners) {
      listener(locale);
    }
  }

  t(key: string, params?: MessageParams): string {
    return interpolate(this.resolve(key), params);
  }

  has(key: string, locale = this.currentLocale): boolean {
    return this.messages.get(locale)?.[key] !== undefined;
  }

  formatNumber(value: number, options?: Intl.NumberFormatOptions): string {
    return new Intl.NumberFormat(this.currentLocale, options).format(value);
  }

  formatDate(
    value: Date | number | string | null | undefined,
    options?: Intl.DateTimeFormatOptions
  ): string {
    return formatDateValue(this.currentLocale, value, options);
  }

  onLocaleChange(listener: (locale: Locale) => void): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private resolve(key: string): string {
    const current = this.messages.get(this.currentLocale)?.[key];
    if (current !== undefined) {
      return current;
    }
    const fallback = this.messages.get(this.fallbackLocale)?.[key];
    if (fallback !== undefined) {
      return fallback;
    }
    return this.missingKey(key, this.currentLocale);
  }

  private async loadLocale(locale: Locale): Promise<void> {
    if (this.messages.has(locale) || !this.loader) {
      return;
    }
    const existing = this.loading.get(locale);
    if (existing) {
      return existing;
    }
    const promise = this.loader
      .load(locale)
      .then((tree) => {
        this.messages.set(locale, flattenMessages(tree));
      })
      .finally(() => {
        this.loading.delete(locale);
      });
    this.loading.set(locale, promise);
    return promise;
  }
}

export function createI18n(options: I18nOptions): I18n {
  return new I18n(options);
}
