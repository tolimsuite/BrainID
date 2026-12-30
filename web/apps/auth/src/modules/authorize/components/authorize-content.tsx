import { CheckOutlined, AppstoreOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { UserAvatar } from '@brainid/site-ui';
import { Avatar, Button } from 'antd';
import type { ReactElement } from 'react';

import type { AuthorizeInfo } from '../model';
import { authorizeDisplayName, scopeTranslationKey, uniqueScopes } from '../model';
import type { AuthorizeAction } from '../hooks/use-authorize';
import useStyles from '../style';

export interface AuthorizeContentProps {
  info: AuthorizeInfo;
  submitting: boolean;
  pendingAction: AuthorizeAction | null;
  onApprove: () => void;
  onDeny: () => void;
  onSwitchAccount: () => void;
}

export const AuthorizeContent = ({
  info,
  submitting,
  pendingAction,
  onApprove,
  onDeny,
  onSwitchAccount
}: AuthorizeContentProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const displayName = authorizeDisplayName(info.user);
  const scopes = uniqueScopes(info.scopes);
  const permissions = [
    t('pages.authorize.permission.login'),
    ...scopes.map((scope) => {
      const key = scopeTranslationKey(scope);
      return key ? t(key) : scope;
    })
  ];
  const showUsername = Boolean(info.user.username) && info.user.username !== displayName;

  return (
    <>
      <div className={styles.appHeader}>
        <Avatar
          alt={info.appName}
          className={styles.appIcon}
          icon={!info.appIcon ? <AppstoreOutlined aria-hidden="true" /> : undefined}
          shape="square"
          size={56}
          src={info.appIcon || undefined}
        />
        <div className={styles.appIdentity}>
          <div className={styles.appName}>{info.appName}</div>
          {info.appCode && <div className={styles.appCode}>{info.appCode}</div>}
        </div>
      </div>
      <h1 className={styles.title} id="authorize-title">
        {t('pages.authorize.title')}
      </h1>
      <p className={styles.description}>
        {t('pages.authorize.description', { app: info.appName })}
      </p>
      <div className={styles.account}>
        <UserAvatar
          avatar={info.user.avatar || undefined}
          size={44}
          username={displayName || info.user.username}
        />
        <div className={styles.accountInfo}>
          <div className={styles.accountName}>{displayName}</div>
          {showUsername && (
            <div className={styles.accountUsername}>@{info.user.username}</div>
          )}
        </div>
        <Button
          className={styles.switchButton}
          disabled={submitting}
          loading={pendingAction === 'switch'}
          onClick={onSwitchAccount}
          type="link"
        >
          {t('pages.authorize.account.switch')}
        </Button>
      </div>
      <section aria-labelledby="authorize-permissions-title" className={styles.permissions}>
        <h2 className={styles.sectionTitle} id="authorize-permissions-title">
          {t('pages.authorize.permissions.title')}
        </h2>
        <ul className={styles.scopeList}>
          {permissions.map((permission, index) => (
            <li className={styles.scopeItem} key={`${permission}-${index}`}>
              <span aria-hidden="true" className={styles.scopeIcon}>
                <CheckOutlined />
              </span>
              <span className={styles.scopeText}>{permission}</span>
            </li>
          ))}
        </ul>
      </section>
      <div className={styles.actions}>
        <Button
          block
          className={styles.approveButton}
          disabled={submitting}
          loading={pendingAction === 'approve'}
          onClick={onApprove}
          size="large"
          type="primary"
        >
          {t('pages.authorize.approve')}
        </Button>
        <Button
          block
          className={styles.denyButton}
          disabled={submitting}
          loading={pendingAction === 'deny'}
          onClick={onDeny}
          size="large"
        >
          {t('pages.authorize.deny')}
        </Button>
      </div>
    </>
  );
};
