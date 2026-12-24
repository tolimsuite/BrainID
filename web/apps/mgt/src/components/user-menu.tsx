import { DownOutlined } from '@ant-design/icons';
import { useAuth } from '@brainid/site-authentication/react';
import { useTranslation } from '@brainid/site-i18n/react';
import { AvatarDropdown } from '@brainid/site-ui';
import { App, Avatar } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token, css }) => ({
  user: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: 8,
    maxWidth: 200,
    padding: '5px 10px 5px 5px',
    border: `1px solid ${token.colorBorderSecondary}`,
    borderRadius: 'var(--brainid-radius-pill)',
    backgroundColor: token.colorBgContainer,
    cursor: 'pointer',
    '&:hover': {
      backgroundColor: token.colorBgTextHover
    }
  }),
  userCompact: css({
    justifyContent: 'center',
    gap: 0,
    width: 36,
    height: 36,
    padding: 0,
    borderColor: 'transparent',
    backgroundColor: 'transparent'
  }),
  avatar: css({
    flexShrink: 0,
    backgroundColor: `${token.colorPrimaryBg} !important`,
    color: `${token.colorPrimaryText} !important`,
    fontSize: token.fontSizeSM
  }),
  name: css({
    overflow: 'hidden',
    color: token.colorText,
    fontSize: token.fontSize,
    lineHeight: '22px',
    whiteSpace: 'nowrap',
    textOverflow: 'ellipsis'
  }),
  arrow: css({
    color: token.colorTextTertiary,
    fontSize: 10
  })
}));

export interface UserMenuProps {
  compact?: boolean;
}

export const UserMenu = ({ compact = false }: UserMenuProps): ReactElement => {
  const { styles, cx } = useStyles();
  const { message } = App.useApp();
  const t = useTranslation();
  const { currentUser, logout } = useAuth();

  const name = currentUser?.fullName || currentUser?.username || '';

  const handleLogout = async (): Promise<void> => {
    try {
      const logoutUrl = await logout();
      window.location.replace(logoutUrl);
    } catch {
      message.error(t('app.logout_failed'));
    }
  };

  return (
    <AvatarDropdown
      currentUser={{ username: name, avatar: currentUser?.avatar }}
      onLogout={handleLogout}
    >
      <button
        type="button"
        className={cx(styles.user, compact && styles.userCompact)}
        aria-label={name}
      >
        <Avatar size={24} className={styles.avatar} src={currentUser?.avatar || undefined}>
          {name.substring(0, 1)}
        </Avatar>
        {!compact && (
          <>
            <span className={styles.name}>{name}</span>
            <DownOutlined className={styles.arrow} />
          </>
        )}
      </button>
    </AvatarDropdown>
  );
};

export default UserMenu;
