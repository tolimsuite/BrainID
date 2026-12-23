import { GlobalOutlined } from '@ant-design/icons';
import { useLocale, useLocaleSwitcher } from '@brainid/site-i18n/react';
import { Dropdown } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

import About from '../about';
import { AvatarDropdown } from './avatar-dropdown';
import type { AvatarDropdownProps } from './avatar-dropdown';

export * from './avatar-dropdown';

export type RightContentProps = Omit<AvatarDropdownProps, 'children'> &
  Readonly<{ children?: AvatarDropdownProps['children'] }>;

const LOCALES = [
  { key: 'zh-CN', label: '中文' },
  { key: 'en-US', label: 'EN' }
];

const useStyles = createStyles(({ token }) => ({
  main: {
    display: 'flex',
    height: 48,
    marginLeft: 'auto',
    overflow: 'hidden',
    gap: 8
  },
  action: {
    display: 'flex',
    alignItems: 'center',
    height: 48,
    marginLeft: 'auto',
    overflow: 'hidden',
    cursor: 'pointer',
    padding: '0 12px',
    borderRadius: token.borderRadius,
    border: 'none',
    background: 'transparent',
    '&:hover': {
      backgroundColor: token.colorBgTextHover
    }
  }
}));

export const RightContent = ({ children, ...avatarProps }: RightContentProps): ReactElement => {
  const { styles } = useStyles();
  const locale = useLocale();
  const switchLocale = useLocaleSwitcher();

  return (
    <div className={styles.main}>
      <About />
      <Dropdown
        menu={{
          selectedKeys: [locale],
          items: LOCALES.map((item) => ({ key: item.key, label: item.label })),
          onClick: ({ key }) => {
            void switchLocale(key);
          }
        }}
      >
        <button type="button" className={styles.action} aria-label="language">
          <GlobalOutlined />
        </button>
      </Dropdown>
      <AvatarDropdown {...avatarProps}>{children}</AvatarDropdown>
    </div>
  );
};

export default RightContent;
