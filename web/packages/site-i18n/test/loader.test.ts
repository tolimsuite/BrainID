import { describe, expect, it, vi } from 'vitest';

import { createFetchLoader, createObjectLoader } from '../src/loader';

describe('createObjectLoader', () => {
  it('resolves registered trees', async () => {
    const loader = createObjectLoader({ 'en-US': { hello: 'Hello' } });
    await expect(loader.load('en-US')).resolves.toEqual({ hello: 'Hello' });
  });

  it('rejects unknown locales', async () => {
    const loader = createObjectLoader({});
    await expect(loader.load('de-DE')).rejects.toThrow('Missing i18n resources for locale: de-DE');
  });
});

describe('createFetchLoader', () => {
  it('requests the locale file under the normalized base url', async () => {
    const fetchImpl = vi.fn<typeof fetch>(async () => Response.json({ hello: 'Hola' }));
    const loader = createFetchLoader({
      baseUrl: 'https://cdn.example.com/i18n/',
      fetch: fetchImpl
    });

    await expect(loader.load('es-ES')).resolves.toEqual({ hello: 'Hola' });
    expect(fetchImpl).toHaveBeenCalledWith('https://cdn.example.com/i18n/es-ES.json', undefined);
  });

  it('fails when the request fails', async () => {
    const loader = createFetchLoader({
      baseUrl: 'https://cdn.example.com/i18n',
      fetch: async () => new Response('nope', { status: 404 })
    });

    await expect(loader.load('es-ES')).rejects.toThrow(
      'Unable to load i18n resources for es-ES: 404'
    );
  });
});
