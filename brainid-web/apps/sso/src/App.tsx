import { BrowserRouter, Navigate, Route, Routes } from 'react-router';

import { Toaster } from '@brainid/share-ui';

import { SessionProvider } from './auth/session';
import { I18nProvider } from './i18n';
import { ErrorPage } from './pages/ErrorPage';
import { LoginPage } from './pages/LoginPage';
import { LogoutPage } from './pages/LogoutPage';
import { MfaPage } from './pages/MfaPage';
import { ToastDemoPage } from './pages/ToastDemoPage';
import { TrustPage } from './pages/TrustPage';

export function App() {
  return (
    <BrowserRouter>
      <I18nProvider>
        <SessionProvider>
          <Routes>
            <Route path="/" element={<Navigate to="/login" replace />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/login/mfa" element={<MfaPage />} />
            <Route path="/login/trust" element={<TrustPage />} />
            <Route path="/logout" element={<LogoutPage />} />
            <Route path="/error" element={<ErrorPage />} />
            <Route path="/toast-demo" element={<ToastDemoPage />} />
            <Route path="*" element={<Navigate to="/error?code=404" replace />} />
          </Routes>
          <Toaster position="top-right" richColors closeButton offset={16} />
        </SessionProvider>
      </I18nProvider>
    </BrowserRouter>
  );
}
