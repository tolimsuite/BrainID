import { createStyles } from 'antd-style';

export default createStyles(({ css }) => ({
  page: css({
    display: 'flex',
    flexDirection: 'column',
    minHeight: '100vh',
    backgroundColor: 'var(--brainid-bg)'
  }),
  header: css({
    position: 'sticky',
    top: 0,
    zIndex: 20,
    borderBottom: '1px solid var(--brainid-border-subtle)',
    background: 'var(--brainid-glass)',
    backdropFilter: 'blur(16px)'
  }),
  headerInner: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 16,
    width: '100%',
    maxWidth: 1120,
    height: 64,
    margin: '0 auto',
    padding: '0 24px'
  }),
  headerActions: css({
    display: 'flex',
    alignItems: 'center',
    gap: 8
  }),
  shell: css({
    width: '100%',
    maxWidth: 1120,
    margin: '0 auto',
    padding: '40px 24px 64px',
    '@media (max-width: 767px)': {
      padding: '28px 16px 48px'
    }
  }),
  heading: css({
    marginBottom: 24
  }),
  title: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 30,
    fontWeight: 600,
    letterSpacing: '-0.02em',
    lineHeight: 1.25
  }),
  description: css({
    margin: '8px 0 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    lineHeight: 1.6
  }),
  main: css({
    display: 'flex',
    alignItems: 'flex-start',
    gap: 24,
    '@media (max-width: 1023px)': {
      flexDirection: 'column',
      alignItems: 'stretch'
    }
  }),
  navPanel: css({
    position: 'sticky',
    top: 88,
    flex: '0 0 224px',
    padding: 8,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 20,
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    '@media (max-width: 1023px)': {
      position: 'static',
      flexBasis: 'auto',
      width: '100%',
      padding: 4,
      overflowX: 'auto',
      overscrollBehaviorX: 'contain'
    }
  }),
  navMenu: css({
    width: '100%',
    borderInlineEnd: 0,
    backgroundColor: 'transparent'
  }),
  contentPanel: css({
    flex: 1,
    minWidth: 0,
    padding: 32,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 24,
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    '@media (max-width: 767px)': {
      padding: 24,
      borderRadius: 20
    }
  }),
  contentHeader: css({
    marginBottom: 24,
    paddingBottom: 16,
    borderBottom: '1px solid var(--brainid-border-subtle)'
  }),
  sectionTitle: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 20,
    fontWeight: 600,
    letterSpacing: '-0.01em',
    lineHeight: 1.35
  }),
  contentBody: css({
    width: '100%',
    maxWidth: 760
  })
}));
