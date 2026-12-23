export type Locale = string;

export interface MessageTree {
  [key: string]: string | MessageTree;
}

export type Messages = Record<string, string>;

export type MessageParams = Record<string, string | number | boolean | null | undefined>;

export type MissingKeyHandler = (key: string, locale: Locale) => string;

export interface MessageLoader {
  load(locale: Locale): Promise<MessageTree>;
}

export interface I18nOptions {
  defaultLocale: Locale;
  fallbackLocale?: Locale;
  initialLocale?: Locale;
  messages?: Record<Locale, MessageTree>;
  loader?: MessageLoader;
  missingKey?: MissingKeyHandler;
}
