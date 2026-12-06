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
      `${name} must be an absolute http(s) URL, for example https://uc.example.com.`
    );
  }
}

function validateProductionEnv(env: Record<string, string>): void {
  const loginUrl = (env.VITE_OAUTH_LOGIN_URL ?? '').trim();
  if (!loginUrl) {
    throw new Error(
      'VITE_OAUTH_LOGIN_URL is required for a production build of the user center. ' +
        'Set it to the absolute OAuth login URL, for example https://oauth.example.com/login.'
    );
  }
  requireHttpUrl('VITE_OAUTH_LOGIN_URL', loginUrl);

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
