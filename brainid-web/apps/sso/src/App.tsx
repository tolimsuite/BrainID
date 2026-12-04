import { RouterProvider } from '@tanstack/react-router';

import { ThemeProvider, Toaster } from '@brainid/share-ui';

import { SessionProvider } from './context/session';
import { I18nProvider } from './i18n';
import { router } from './router';

export function App() {
  return (
    <ThemeProvider attribute="class" defaultTheme="system" enableSystem>
      <I18nProvider>
        <SessionProvider>
          <RouterProvider router={router} />
          <Toaster position="top-right" richColors closeButton offset={16} />
        </SessionProvider>
      </I18nProvider>
    </ThemeProvider>
  );
}
