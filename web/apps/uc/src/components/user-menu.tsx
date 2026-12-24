import { DownOutlined } from '@ant-design/icons';
import { useAuth } from '@brainid/site-authentication/react';
import { useTranslation } from '@brainid/site-i18n/react';
import { AvatarDropdown } from '@brainid/site-ui';
import { Avatar, message } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token, css }) => ({
  user: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: 8,
    maxWidth: 200,
    padding: '4px 10px 4px 4px',
    border: `1px solid ${token.colorBorderSecondary}`,
    borderRadius: 'var(--brainid-radius-pill)',
    backgroundColor: token.colorBgContainer,
    color: token.colorText,
    cursor: 'pointer',
    '&:hover': {
      backgroundColor: token.colorBgTextHover
    },
    '@media (max-width: 600px)': {
      gap: 0,
      padding: 3,
      borderColor: 'transparent',
      backgroundColor: 'transparent'
    }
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
    textOverflow: 'ellipsis',
    '@media (max-width: 600px)': {
      display: 'none'
    }
  }),
  arrow: css({
    color: token.colorTextTertiary,
    fontSize: 10,
    '@media (max-width: 600px)': {
      display: 'none'
    }
  })
}));

export const UserMenu = (): ReactElement => {
  const { styles } = useStyles();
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
      <button type="button" className={styles.user} aria-label={name}>
        <Avatar size={24} className={styles.avatar} src={currentUser?.avatar || undefined}>
          {name.substring(0, 1)}
        </Avatar>
        <span className={styles.name}>{name}</span>
        <DownOutlined className={styles.arrow} />
      </button>
    </AvatarDropdown>
  );
};

export default UserMenu;
