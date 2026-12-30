import {
  CloseCircleOutlined,
  ExclamationCircleOutlined,
  StopOutlined
} from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Button, Spin } from 'antd';
import type { ReactElement } from 'react';

import type { AuthorizeAction } from '../hooks/use-authorize';
import useStyles from '../style';

export type AuthorizeStatusKind = 'loading' | 'missing' | 'error' | 'denied';

export interface AuthorizeStatusProps {
  kind: AuthorizeStatusKind;
  appName?: string;
  message?: string;
  submitting: boolean;
  pendingAction: AuthorizeAction | null;
  onRetry?: () => void;
  onSwitchAccount: () => void;
  onReturnToLogin: () => void;
}

export const AuthorizeStatus = ({
  kind,
  appName,
  message,
  submitting,
  pendingAction,
  onRetry,
  onSwitchAccount,
  onReturnToLogin
}: AuthorizeStatusProps): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();

  if (kind === 'loading') {
    return (
      <div aria-live="polite" className={styles.loading} role="status">
        <Spin size="large" />
        <span className={styles.loadingText}>{t('pages.authorize.loading')}</span>
      </div>
    );
  }

  const isDenied = kind === 'denied';
  const isMissing = kind === 'missing';
  const title = isDenied
    ? t('pages.authorize.denied.title')
    : isMissing
      ? t('pages.authorize.missing.title')
      : t('pages.authorize.error.title');
  const description = isDenied
    ? t('pages.authorize.denied.description', { app: appName ?? '' })
    : isMissing
      ? t('pages.authorize.error.missing_token')
      : message || t('pages.authorize.error.invalid');
  const icon = isDenied ? (
    <StopOutlined aria-hidden="true" />
  ) : isMissing ? (
    <ExclamationCircleOutlined aria-hidden="true" />
  ) : (
    <CloseCircleOutlined aria-hidden="true" />
  );

  return (
    <div className={styles.status} role={kind === 'error' ? 'alert' : 'status'}>
      <span
        className={cx(
          styles.statusIcon,
          kind === 'error' && styles.statusIconError,
          isMissing && styles.statusIconWarning
        )}
        aria-hidden="true"
      >
        {icon}
      </span>
      <h1 className={styles.statusTitle} id="authorize-title">
        {title}
      </h1>
      <p className={styles.statusDescription}>{description}</p>
      <div className={styles.statusActions}>
        {kind === 'error' && onRetry && (
          <Button block onClick={onRetry} size="large" type="primary">
            {t('pages.authorize.retry')}
          </Button>
        )}
        {isDenied && (
          <Button
            block
            disabled={submitting}
            loading={pendingAction === 'switch'}
            onClick={onSwitchAccount}
            size="large"
            type="primary"
          >
            {t('pages.authorize.account.switch')}
          </Button>
        )}
        <Button
          block
          disabled={submitting}
          onClick={onReturnToLogin}
          size="large"
          type={kind === 'missing' ? 'primary' : 'default'}
        >
          {t('pages.authorize.back_to_login')}
        </Button>
      </div>
    </div>
  );
};
