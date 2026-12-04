import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function requireHttpUrl(name: string, value: string): void {
  try {
    const parsed = new URL(value);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      `${name} must be an absolute http(s) URL, for example https://portal.example.com.`
    );
  }
}

function validateProductionEnv(env: Record<string, string>): void {
  const loginUrl = (env.VITE_SSO_LOGIN_URL ?? '').trim();
  if (!loginUrl) {
    throw new Error(
      'VITE_SSO_LOGIN_URL is required for a production build of the portal. ' +
        'Set it to the absolute SSO login URL, for example https://sso.example.com/login.'
    );
  }
  requireHttpUrl('VITE_SSO_LOGIN_URL', loginUrl);

  const consoleUrl = (env.VITE_MGPT_URL ?? '').trim();
  if (!consoleUrl) {
    throw new Error(
      'VITE_MGPT_URL is required for a production build of the portal. ' +
        'Set it to the management console URL, for example https://mgpt.example.com.'
    );
  }
  requireHttpUrl('VITE_MGPT_URL', consoleUrl);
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
      port: 4202,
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
