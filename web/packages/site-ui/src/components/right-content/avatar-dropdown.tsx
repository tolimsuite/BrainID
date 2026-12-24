import { LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Spin } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement, ReactNode } from 'react';

import HeaderDropdown from '../header-dropdown';

export interface RightContentUser {
  username?: string;
  avatar?: string;
}

export interface AvatarDropdownProps {
  currentUser?: RightContentUser;
  children?: ReactNode;
  onProfile?: () => void;
  onLogout?: () => void | Promise<void>;
}

const useStyles = createStyles(({ token }) => ({
  loading: {
    display: 'flex',
    height: 48,
    marginLeft: 'auto',
    overflow: 'hidden',
    alignItems: 'center',
    padding: '0 8px',
    cursor: 'pointer',
    borderRadius: token.borderRadius,
    '&:hover': {
      backgroundColor: token.colorBgTextHover
    }
  }
}));

export const AvatarName = ({ username }: Readonly<{ username?: string }>): ReactElement => (
  <span>{username}</span>
);

export const AvatarDropdown = ({
  currentUser,
  children,
  onProfile,
  onLogout
}: AvatarDropdownProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();

  const onMenuClick = ({ key }: { key: string }): void => {
    if (key === 'logout') {
      void onLogout?.();
      return;
    }
    if (key === 'profile') {
      onProfile?.();
    }
  };

  if (!currentUser?.username) {
    return (
      <span className={styles.loading}>
        <Spin size="small" style={{ marginLeft: 8, marginRight: 8 }} />
      </span>
    );
  }

  return (
    <HeaderDropdown
      trigger={['click']}
      menu={{
        selectedKeys: [],
        onClick: onMenuClick,
        items: [
          ...(onProfile
            ? [
                {
                  key: 'profile',
                  icon: <UserOutlined />,
                  label: t('components.right_content.profile')
                },
                { type: 'divider' as const }
              ]
            : []),
          {
            key: 'logout',
            icon: <LogoutOutlined />,
            label: t('components.right_content.logout')
          }
        ]
      }}
    >
      {children}
    </HeaderDropdown>
  );
};

export default AvatarDropdown;
