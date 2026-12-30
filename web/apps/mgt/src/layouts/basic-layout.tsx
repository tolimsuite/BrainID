import { MenuOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { useAuth } from '@brainid/site-authentication/react';
import { About, AmbientGlow, PageLoading, PageTransition, ThemeToggle, useSystemConfig } from '@brainid/site-ui';
import { ChevronsLeft, ChevronsRight } from 'lucide-react';
import { ProLayout } from '@ant-design/pro-components';
import type { ProLayoutProps } from '@ant-design/pro-components';
import { App, Tooltip } from 'antd';
import { Outlet, useLocation } from '@@/exports';
import { history } from '@@/core/history';
import { useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { CSSProperties, ReactElement } from 'react';

import { useAdministratorPermission } from '../components/administrator-permission';
import { LocaleSwitch } from '../components/locale-switch';
import { UserMenu } from '../components/user-menu';
import { buildMenuData } from './menu';
import useStyles from './style';

const LAYOUT_TOKEN: NonNullable<ProLayoutProps['token']> = {
  bgLayout: 'transparent',
  colorPrimary: 'var(--brainid-accent)',
  sider: {
    colorMenuBackground: 'transparent',
    menuHeight: 40,
    colorBgMenuItemCollapsedElevated: 'var(--brainid-surface-raised)',
    colorMenuItemDivider: 'transparent',
    colorBgMenuItemHover: 'var(--brainid-fill-subtle)',
    colorBgMenuItemActive: 'var(--brainid-fill)',
    colorBgMenuItemSelected: 'var(--brainid-accent-soft)',
    colorTextMenuSelected: 'var(--brainid-accent-text)',
    colorTextMenuItemHover: 'var(--brainid-text)',
    colorTextMenuActive: 'var(--brainid-text)',
    colorTextMenu: 'var(--brainid-text-secondary)',
    colorTextMenuSecondary: 'var(--brainid-text-tertiary)',
    colorTextMenuTitle: 'var(--brainid-text)',
    colorTextSubMenuSelected: 'var(--brainid-accent-text)',
    colorTextCollapsedButton: 'var(--brainid-text-tertiary)',
    colorTextCollapsedButtonHover: 'var(--brainid-text)',
    colorBgCollapsedButton: 'transparent',
    paddingInlineLayoutMenu: 8,
    paddingBlockLayoutMenu: 8
  },
  header: {
    colorBgHeader: 'var(--brainid-bg)',
    colorBgScrollHeader: 'var(--brainid-glass)',
    colorHeaderTitle: 'var(--brainid-text)',
    colorBgMenuItemHover: 'var(--brainid-fill-subtle)',
    colorBgMenuElevated: 'var(--brainid-surface)',
    colorBgMenuItemSelected: 'var(--brainid-accent-soft)',
    colorTextMenuSelected: 'var(--brainid-accent-text)',
    colorTextMenuActive: 'var(--brainid-text)',
    colorTextMenu: 'var(--brainid-text-secondary)',
    colorTextMenuSecondary: 'var(--brainid-text-tertiary)',
    colorBgRightActionsItemHover: 'var(--brainid-fill-subtle)',
    colorTextRightActionsItem: 'var(--brainid-text-secondary)',
    heightLayoutHeader: 56
  },
  pageContainer: {
    colorBgPageContainer: 'transparent',
    colorBgPageContainerFixed: 'transparent',
    paddingInlinePageContainerContent: 24,
    paddingBlockPageContainerContent: 24
  }
};

export const BasicLayout = (): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
  const { message } = App.useApp();
  const { currentUser, loading, logout } = useAuth();
  const { hasPermission } = useAdministratorPermission();
  const { name: systemName, iconUrl: systemIconUrl } = useSystemConfig();
  const { pathname } = useLocation();
  const scrollAreaRef = useRef<HTMLDivElement | null>(null);
  const [scrollbarGutter, setScrollbarGutter] = useState(0);
  const menuData = useMemo(
    () => buildMenuData(t, hasPermission),
    [hasPermission, t]
  );
  const name = currentUser?.fullName || currentUser?.username || '';

  useLayoutEffect(() => {
    const area = scrollAreaRef.current;
    if (!area) {
      return undefined;
    }
    const syncGutter = (): void => {
      setScrollbarGutter(area.offsetWidth - area.clientWidth);
    };
    syncGutter();
    const observer = new ResizeObserver(syncGutter);
    observer.observe(area);
    window.addEventListener('resize', syncGutter);
    return () => {
      observer.disconnect();
      window.removeEventListener('resize', syncGutter);
    };
  }, []);

  useLayoutEffect(() => {
    if (scrollAreaRef.current) {
      scrollAreaRef.current.scrollTop = 0;
    }
  }, [pathname]);

  const viewportStyle = {
    '--brainid-scrollbar-gutter': `${scrollbarGutter}px`
  } as CSSProperties;

  const handleLogout = async (): Promise<void> => {
    try {
      const logoutUrl = await logout();
      window.location.replace(logoutUrl);
    } catch {
      message.error(t('app.logout_failed'));
    }
  };

  return (
    <>
      <AmbientGlow fixed />
      <ProLayout
        className={cx('brainid-pro-layout', styles.layout)}
        layout="side"
        navTheme="light"
        title={systemName}
        logo={systemIconUrl}
        fixSiderbar
        fixedHeader
        siderWidth={240}
        location={{ pathname }}
        route={{ routes: menuData }}
        footerRender={false}
        token={LAYOUT_TOKEN}
        contentStyle={{ padding: 0, background: 'transparent' }}
        menuHeaderRender={(_logo, _title, headerProps) => {
          const collapsed = Boolean(headerProps?.collapsed);
          const toggleLabel = t(collapsed ? 'app.navigation.expand' : 'app.navigation.collapse');
          return (
            <div className={collapsed ? styles.siderHeaderCollapsed : styles.siderHeader}>
              {collapsed ? (
                <img alt={systemName} className={styles.brandMark} src={systemIconUrl} />
              ) : (
                <span className={styles.siderBrand}>
                  <img
                    alt=""
                    className={styles.siderBrandLogo}
                    height={32}
                    src={systemIconUrl}
                    width={32}
                  />
                  <span className={styles.siderBrandName}>{systemName}</span>
                </span>
              )}
              {!headerProps?.isMobile && (
                <Tooltip title={toggleLabel}>
                  <button
                    type="button"
                    className={styles.collapseButton}
                    aria-label={toggleLabel}
                    aria-expanded={!collapsed}
                    onClick={(event) => {
                      event.stopPropagation();
                      headerProps?.onCollapse?.(!collapsed);
                    }}
                  >
                    {collapsed ? (
                      <ChevronsRight aria-hidden="true" size={18} />
                    ) : (
                      <ChevronsLeft aria-hidden="true" size={18} />
                    )}
                  </button>
                </Tooltip>
              )}
            </div>
          );
        }}
        collapsedButtonRender={false}
        onMenuHeaderClick={() => history.push('/dashboard')}
        headerRender={(headerProps) => (
          <div className={styles.mobileHeader}>
            <button
              type="button"
              className={styles.mobileMenuButton}
              aria-label={t('app.navigation.open')}
              aria-expanded={!headerProps.collapsed}
              onClick={() => headerProps.onCollapse?.(!headerProps.collapsed)}
            >
              <MenuOutlined aria-hidden="true" />
            </button>
            <span className={styles.mobileBrand}>
              <img alt="" className={styles.mobileBrandLogo} height={28} src={systemIconUrl} width={28} />
              <span className={styles.mobileBrandName}>{systemName}</span>
            </span>
            <div className={styles.mobileHeaderActions}>
              <About />
              <ThemeToggle />
              <LocaleSwitch inline compact />
              <UserMenu compact />
            </div>
          </div>
        )}
        menuFooterRender={(footerProps) => {
          const collapsed = Boolean(footerProps?.collapsed);
          return (
            <div className={cx(styles.siderFooter, collapsed && styles.siderFooterCollapsed)}>
              <About />
              <ThemeToggle />
              <LocaleSwitch inline compact />
              <div className={cx(styles.siderUser, collapsed && styles.siderUserCollapsed)}>
                <UserMenu compact={collapsed} />
              </div>
            </div>
          );
        }}
        menuItemRender={(item, dom) => (
          <a
            href={item.path}
            onClick={(event) => {
              event.preventDefault();
              if (item.path) {
                history.push(item.path);
              }
            }}
          >
            {dom}
          </a>
        )}
      >
        <div className={styles.viewport} style={viewportStyle}>
          <div aria-hidden="true" className={styles.workspace} />
          <div className={styles.scrollArea} ref={scrollAreaRef}>
            <PageTransition className={styles.transition} transitionKey={pathname}>
              {loading ? <PageLoading /> : <Outlet />}
            </PageTransition>
          </div>
        </div>
      </ProLayout>
    </>
  );
};

export default BasicLayout;
