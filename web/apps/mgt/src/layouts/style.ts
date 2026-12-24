import { createStyles } from 'antd-style';

export default createStyles(({ css }) => ({
  layout: css({
    height: '100dvh',
    minHeight: 0,
    overflow: 'hidden',
    '& .ant-layout': {
      height: '100%',
      minHeight: 0
    },
    '& .ant-pro-layout-container': {
      height: '100%',
      minHeight: 0
    },
    '& .ant-pro-layout-content': {
      height: '100%',
      minHeight: 0,
      overflow: 'hidden'
    },
    '& .ant-pro-sider .ant-layout-sider-children': {
      borderInlineEnd: 0,
      marginInlineEnd: 0
    },
    '& .ant-pro-base-menu-vertical-item-title-collapsed': {
      width: '100%',
      minWidth: 0,
      height: '100%'
    },
    '& .ant-menu-inline-collapsed .ant-pro-base-menu-vertical-menu-item .ant-menu-title-content > a': {
      width: '100%'
    },
    '& .ant-pro-sider-menu.ant-menu-inline-collapsed .ant-menu-item, & .ant-pro-sider-menu.ant-menu-inline-collapsed .ant-menu-submenu-title': {
      width: 36,
      height: 36,
      marginInline: 6,
      borderRadius: '50%'
    }
  }),
  viewport: css({
    position: 'relative',
    flex: '1 1 auto',
    minHeight: 0,
    overflow: 'hidden'
  }),
  workspace: css({
    position: 'absolute',
    insetBlock: 8,
    insetInlineStart: 0,
    insetInlineEnd: 'calc(8px + var(--brainid-scrollbar-gutter, 0px))',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 24,
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    pointerEvents: 'none',
    '@media (max-width: 767px)': {
      insetBlock: 0,
      insetInlineEnd: 'var(--brainid-scrollbar-gutter, 0px)',
      border: 0,
      borderRadius: 0
    }
  }),
  scrollArea: css({
    position: 'absolute',
    insetBlock: 8,
    insetInlineStart: 0,
    insetInlineEnd: 0,
    minWidth: 0,
    overflowX: 'hidden',
    overflowY: 'auto',
    overscrollBehavior: 'contain',
    paddingInlineEnd: 8,
    scrollbarGutter: 'stable',
    '&::-webkit-scrollbar': { width: 8 },
    '&::-webkit-scrollbar-track': { backgroundColor: 'transparent' },
    '&::-webkit-scrollbar-thumb': {
      borderRadius: 8,
      backgroundColor: 'var(--brainid-border-strong)'
    },
    '&::-webkit-scrollbar-thumb:hover': {
      backgroundColor: 'var(--brainid-text-tertiary)'
    },
    '@media (max-width: 767px)': {
      insetBlock: 0,
      paddingInlineEnd: 0
    }
  }),
  transition: css({
    width: '100%',
    minWidth: 0
  }),
  siderFooter: css({
    display: 'flex',
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 4,
    marginTop: 8,
    paddingTop: 12,
    paddingInline: 4,
    borderTop: '1px solid var(--brainid-border-subtle)'
  }),
  siderFooterCollapsed: css({
    flexDirection: 'column',
    justifyContent: 'center',
    alignItems: 'center',
    paddingInline: 0
  }),
  siderUser: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'flex-end',
    flex: '1 1 auto',
    minWidth: 0,
    '& button': {
      maxWidth: '100%'
    }
  }),
  siderUserCollapsed: css({
    flex: '0 0 auto',
    width: 'auto',
    justifyContent: 'center'
  }),
  siderHeader: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 8,
    width: '100%',
    minWidth: 0
  }),
  siderHeaderCollapsed: css({
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    gap: 4
  }),
  collapseButton: css({
    display: 'inline-flex',
    alignItems: 'center',
    justifyContent: 'center',
    flex: '0 0 auto',
    width: 36,
    height: 36,
    padding: 0,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: '50%',
    backgroundColor: 'var(--brainid-fill-subtle)',
    color: 'var(--brainid-text-secondary)',
    cursor: 'pointer',
    '&:hover': {
      backgroundColor: 'var(--brainid-fill)',
      color: 'var(--brainid-text)'
    }
  }),
  siderBrand: css({
    display: 'flex',
    alignItems: 'center',
    gap: 8,
    minWidth: 0
  }),
  siderBrandLogo: css({
    display: 'block',
    flex: '0 0 auto'
  }),
  siderBrandName: css({
    color: 'var(--brainid-text)',
    fontSize: 16,
    fontWeight: 600,
    lineHeight: 1.3,
    whiteSpace: 'nowrap'
  }),
  brandMark: css({
    display: 'block',
    width: 32,
    height: 32
  }),
  mobileHeader: css({
    display: 'flex',
    alignItems: 'center',
    gap: 8,
    height: 56,
    padding: '0 12px',
    borderBottom: '1px solid var(--brainid-border-subtle)',
    background: 'var(--brainid-glass)',
    backdropFilter: 'blur(16px)'
  }),
  mobileBrand: css({
    display: 'flex',
    alignItems: 'center',
    gap: 8,
    minWidth: 0,
    flex: '1 1 auto'
  }),
  mobileBrandLogo: css({
    display: 'block',
    flex: '0 0 auto'
  }),
  mobileBrandName: css({
    overflow: 'hidden',
    color: 'var(--brainid-text)',
    fontSize: 15,
    fontWeight: 600,
    lineHeight: 1.3,
    textOverflow: 'ellipsis',
    whiteSpace: 'nowrap'
  }),
  mobileMenuButton: css({
    display: 'inline-grid',
    placeItems: 'center',
    flex: '0 0 auto',
    width: 36,
    height: 36,
    padding: 0,
    border: 0,
    borderRadius: 10,
    backgroundColor: 'transparent',
    color: 'var(--brainid-text-secondary)',
    fontSize: 18,
    cursor: 'pointer',
    '&:hover': {
      backgroundColor: 'var(--brainid-fill-subtle)',
      color: 'var(--brainid-text)'
    }
  }),
  mobileHeaderActions: css({
    display: 'flex',
    alignItems: 'center',
    gap: 4,
    marginLeft: 'auto'
  })
}));
