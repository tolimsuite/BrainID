import { useTranslation } from '@brainid/site-i18n/react';
import { AmbientGlow, Reveal } from '@brainid/site-motion';
import { useSystemConfig } from '@brainid/site-ui';
import type { ReactElement } from 'react';

import { AuthUtilities } from '../../components/auth-utilities';
import { Brand } from '../../components/brand';
import { AuthorizeContent } from './components/authorize-content';
import { AuthorizeStatus } from './components/authorize-status';
import { useAuthorize } from './hooks/use-authorize';
import useStyles from './style';

export const AuthorizePage = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { footerText, copyright, showFooter } = useSystemConfig();
  const {
    phase,
    info,
    errorMessage,
    submitting,
    pendingAction,
    approve,
    deny,
    switchAccount,
    retry,
    returnToLogin
  } = useAuthorize();
  const showFooterContent = showFooter && Boolean(footerText || copyright);

  return (
    <div className={styles.page}>
      <AmbientGlow fixed />
      <header className={styles.topbar}>
        <Brand />
        <AuthUtilities />
      </header>
      <main className={styles.main}>
        <Reveal className={styles.cardWrap}>
          <section className={styles.card}>
            {phase === 'loading' && (
              <AuthorizeStatus
                kind="loading"
                onReturnToLogin={returnToLogin}
                onSwitchAccount={() => {
                  void switchAccount();
                }}
                pendingAction={pendingAction}
                submitting={submitting}
              />
            )}
            {phase === 'ready' && info && (
              <AuthorizeContent
                info={info}
                onApprove={() => {
                  void approve();
                }}
                onDeny={() => {
                  void deny();
                }}
                onSwitchAccount={() => {
                  void switchAccount();
                }}
                pendingAction={pendingAction}
                submitting={submitting}
              />
            )}
            {phase === 'missing' && (
              <AuthorizeStatus
                kind="missing"
                onReturnToLogin={returnToLogin}
                onSwitchAccount={() => {
                  void switchAccount();
                }}
                pendingAction={pendingAction}
                submitting={submitting}
              />
            )}
            {phase === 'error' && (
              <AuthorizeStatus
                kind="error"
                message={errorMessage}
                onRetry={() => {
                  void retry();
                }}
                onReturnToLogin={returnToLogin}
                onSwitchAccount={() => {
                  void switchAccount();
                }}
                pendingAction={pendingAction}
                submitting={submitting}
              />
            )}
            {phase === 'denied' && (
              <AuthorizeStatus
                appName={info?.appName}
                kind="denied"
                onReturnToLogin={returnToLogin}
                onSwitchAccount={() => {
                  void switchAccount();
                }}
                pendingAction={pendingAction}
                submitting={submitting}
              />
            )}
          </section>
        </Reveal>
      </main>
      {showFooterContent && (
        <footer className={styles.footer}>
          {footerText && <span>{footerText}</span>}
          {copyright && <span>{copyright}</span>}
        </footer>
      )}
    </div>
  );
};

export default AuthorizePage;
