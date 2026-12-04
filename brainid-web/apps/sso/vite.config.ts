import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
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
});
