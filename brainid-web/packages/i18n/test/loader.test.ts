import { describe, expect, it, vi } from 'vitest';

import { createFetchLoader, createObjectLoader } from '../src/loader';

describe('createObjectLoader', () => {
  it('returns configured resources', async () => {
    const loader = createObjectLoader({ 'en-US': { greeting: 'Hello' } });

    await expect(loader.load('en-US')).resolves.toEqual({ greeting: 'Hello' });
    await expect(loader.load('fr-FR')).rejects.toThrow('fr-FR');
  });
});

describe('createFetchLoader', () => {
  it('loads locale json from the base url', async () => {
    const fetchImpl = vi.fn(
      async () => new Response(JSON.stringify({ greeting: 'Hello' }), { status: 200 })
    );
    const loader = createFetchLoader({
      baseUrl: 'https://cdn.example.com/i18n/',
      fetch: fetchImpl as unknown as typeof fetch
    });

    await expect(loader.load('en-US')).resolves.toEqual({ greeting: 'Hello' });
    expect(fetchImpl).toHaveBeenCalledWith('https://cdn.example.com/i18n/en-US.json', undefined);
  });

  it('rejects failed responses', async () => {
    const fetchImpl = vi.fn(async () => new Response('', { status: 404 }));
    const loader = createFetchLoader({
      baseUrl: 'https://cdn.example.com/i18n',
      fetch: fetchImpl as unknown as typeof fetch
    });

    await expect(loader.load('en-US')).rejects.toThrow('404');
  });
});
