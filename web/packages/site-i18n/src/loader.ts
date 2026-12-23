import type { Locale, MessageLoader, MessageTree } from './types';

export function createObjectLoader(resources: Record<Locale, MessageTree>): MessageLoader {
  return {
    async load(locale: Locale): Promise<MessageTree> {
      const tree = resources[locale];
      if (!tree) {
        throw new Error(`Missing i18n resources for locale: ${locale}`);
      }
      return tree;
    }
  };
}

export interface FetchMessageLoaderOptions {
  baseUrl: string;
  fetch?: typeof fetch;
  requestInit?: RequestInit;
}

export function createFetchLoader(options: FetchMessageLoaderOptions): MessageLoader {
  const fetchImpl = options.fetch ?? globalThis.fetch;
  const baseUrl = options.baseUrl.replace(/\/+$/, '');
  return {
    async load(locale: Locale): Promise<MessageTree> {
      const response = await fetchImpl(
        `${baseUrl}/${encodeURIComponent(locale)}.json`,
        options.requestInit
      );
      if (!response.ok) {
        throw new Error(`Unable to load i18n resources for ${locale}: ${response.status}`);
      }
      return (await response.json()) as MessageTree;
    }
  };
}
