import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 4200,
    proxy: {
      '/apis': {
        target: process.env.VITE_API_PROXY_TARGET ?? 'http://localhost:9000',
        changeOrigin: true
      }
    }
  }
});
