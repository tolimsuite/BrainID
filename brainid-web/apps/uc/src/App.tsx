import { RouterProvider } from '@tanstack/react-router';

import { Provider } from 'jotai';

import { ThemeProvider, Toaster } from '@brainid/share-ui';

import { I18nProvider } from './i18n';
import { router } from './router';
import { SessionBootstrap } from './store/session';

export function App() {
  return (
    <ThemeProvider attribute="class" defaultTheme="system" enableSystem>
      <I18nProvider>
        <Provider>
          <SessionBootstrap>
            <RouterProvider router={router} />
            <Toaster position="top-right" richColors closeButton offset={16} />
          </SessionBootstrap>
        </Provider>
      </I18nProvider>
    </ThemeProvider>
  );
}
