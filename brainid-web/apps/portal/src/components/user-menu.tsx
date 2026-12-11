import { DownOutlined } from '@ant-design/icons';
import { useAuth } from '@brainid/site-authentication/react';
import { AvatarDropdown } from '@brainid/site-ui';
import { Avatar } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

import { history } from '@@/core/history';

const useStyles = createStyles(({ token, css }) => ({
  user: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: 6,
    maxWidth: 200,
    padding: '2px 6px',
    borderRadius: token.borderRadius,
    cursor: 'pointer',
    '&:hover': {
      backgroundColor: token.colorBgTextHover
    }
  }),
  avatar: css({
    flexShrink: 0,
    backgroundColor: `${token.colorPrimary} !important`,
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

export const UserMenu = (): ReactElement => {
  const { styles } = useStyles();
  const { currentUser, logout } = useAuth();

  const name = currentUser?.fullName || currentUser?.username || '';

  const handleLogout = async (): Promise<void> => {
    let logoutUrl: string | undefined;
    try {
      logoutUrl = await logout();
    } catch {
      // A failed server logout still leaves the local session; fall back to the SSO entry point.
    }
    window.location.replace(logoutUrl ?? '/oauth2/authorization/portal');
  };

  return (
    <AvatarDropdown
      currentUser={{ username: name, avatar: currentUser?.avatar }}
      onProfile={() => history.push('/account')}
      onLogout={handleLogout}
    >
      <span className={styles.user}>
        <Avatar size={24} className={styles.avatar} src={currentUser?.avatar || undefined}>
          {name.substring(0, 1)}
        </Avatar>
        <span className={styles.name}>{name}</span>
        <DownOutlined className={styles.arrow} />
      </span>
    </AvatarDropdown>
  );
};

export default UserMenu;
