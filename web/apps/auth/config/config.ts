import { defineConfig } from '@umijs/max';

import {
  BrainIdObfuscatorPlugin,
  applicationOwnedModuleTest
} from '../../../config/obfuscation';
import routes from './routes';

const API_PROXY_TARGET = process.env.BRAINID_AUTH_PROXY_TARGET ?? 'http://localhost:1990';

export default defineConfig({
  favicons: ['/ui-assets/BrainID.svg'],
  title: 'BrainID Authentication Center',
  hash: true,
  esbuildMinifyIIFE: true,

  mfsu: false,
  devtool: false,
  antd: {},
  routes,
  proxy: {
    '/apis': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    }
  },
  chainWebpack(memo, { env, webpack }) {
    if (env === 'production') {
      // Split the app shell out of the vendor-heavy Umi entry so it can be obfuscated separately.
      memo.optimization.splitChunks({
        cacheGroups: {
          brainidApplicationShell: {
            test: applicationOwnedModuleTest('auth'),
            name: 'brainid-app-shell',
            chunks: (chunk: { name?: string | null }) => chunk.name === 'umi',
            enforce: true,
            priority: 40,
            minSize: 0,
            minChunks: 1
          }
        }
      });
    }
    if (env === 'production' && process.env.BRAINID_OBFUSCATION !== 'false') {
      memo.plugin('brainid-obfuscator').use(BrainIdObfuscatorPlugin, [webpack, 'auth']);
    }
  },
  npmClient: 'npm'
});
