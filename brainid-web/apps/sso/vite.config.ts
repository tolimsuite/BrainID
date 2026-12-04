import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function validateProductionEnv(env: Record<string, string>): void {
  const portalUrl = (env.VITE_PORTAL_URL ?? '').trim();
  if (!portalUrl) {
    throw new Error(
      'VITE_PORTAL_URL is required for a production build of the SSO portal. ' +
        'Set it to the application portal origin so sign-ins without a redirect target can ' +
        'hand off to the portal, for example https://portal.example.com.'
    );
  }
  try {
    const parsed = new URL(portalUrl);
    const valid =
      (parsed.protocol === 'https:' || parsed.protocol === 'http:') &&
      parsed.pathname === '/' &&
      !parsed.search &&
      !parsed.hash;
    if (!valid) {
      throw new Error('not an origin');
    }
  } catch {
    throw new Error(
      'VITE_PORTAL_URL must be an origin such as https://portal.example.com so the ' +
        '/login/callback handoff target can be built.'
    );
  }

  const raw = (env.VITE_ALLOWED_REDIRECT_ORIGINS ?? '').trim();
  const origins = raw
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);
  if (origins.length === 0) {
    throw new Error(
      'VITE_ALLOWED_REDIRECT_ORIGINS is required for a production build of the SSO portal. ' +
        'Set a comma-separated list of trusted redirect origins and include the management ' +
        'console origin, for example https://sso.example.com,https://mgpt.example.com.'
    );
  }
  for (const origin of origins) {
    try {
      const parsed = new URL(origin);
      const valid =
        (parsed.protocol === 'https:' || parsed.protocol === 'http:') &&
        parsed.pathname === '/' &&
        !parsed.search &&
        !parsed.hash;
      if (!valid) {
        throw new Error('not an origin');
      }
    } catch {
      throw new Error(
        `VITE_ALLOWED_REDIRECT_ORIGINS contains an invalid entry "${origin}". ` +
          'Each entry must be an origin such as https://mgpt.example.com; include the ' +
          'management console origin so its /login/callback target is accepted.'
      );
    }
  }
}

export default defineConfig(({ command, mode }) => {
  if (command === 'build' && mode === 'production') {
    validateProductionEnv(loadEnv(mode, appDir, ''));
  }
  return {
    plugins: [react()],
    resolve: {
      alias: {
        '@brand-assets': fileURLToPath(new URL('../../../assets', import.meta.url))
      }
    },
    server: {
      port: 4200,
      fs: {
        allow: [fileURLToPath(new URL('../../..', import.meta.url))]
      },
      proxy: {
        '/apis': {
          target: process.env.VITE_API_PROXY_TARGET ?? 'http://localhost:9000',
          changeOrigin: true
        }
      }
    }
  };
});
