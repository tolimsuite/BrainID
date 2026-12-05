import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function validateProductionEnv(env: Record<string, string>): void {
  const loginUrl = (env.VITE_SSO_LOGIN_URL ?? '').trim();
  if (!loginUrl) {
    throw new Error(
      'VITE_SSO_LOGIN_URL is required for a production build of the management console. ' +
        'Set it to the absolute SSO login URL, for example https://sso.example.com/login.'
    );
  }
  try {
    const parsed = new URL(loginUrl);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      'VITE_SSO_LOGIN_URL must be an absolute http(s) URL, for example https://sso.example.com/login.'
    );
  }

  const portalUrl = (env.VITE_PORTAL_URL ?? '').trim();
  if (!portalUrl) {
    throw new Error(
      'VITE_PORTAL_URL is required for a production build of the management console. ' +
        'Set it to the application portal URL, for example https://portal.example.com.'
    );
  }
  try {
    const parsed = new URL(portalUrl);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      'VITE_PORTAL_URL must be an absolute http(s) URL, for example https://portal.example.com.'
    );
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
      port: 4201,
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
