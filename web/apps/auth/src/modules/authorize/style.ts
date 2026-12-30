import { createStyles } from 'antd-style';

export default createStyles(({ css, token }) => ({
  page: css({
    position: 'relative',
    isolation: 'isolate',
    display: 'flex',
    flexDirection: 'column',
    minHeight: '100dvh',
    padding: 'var(--brainid-space-6)',
    overflowX: 'hidden',
    backgroundColor: 'var(--brainid-bg)',
    '@media (max-width: 480px)': {
      padding: 'var(--brainid-space-4)'
    }
  }),
  topbar: css({
    position: 'relative',
    zIndex: 2,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 'var(--brainid-space-3)',
    width: '100%',
    maxWidth: 1120,
    margin: '0 auto'
  }),
  main: css({
    position: 'relative',
    zIndex: 2,
    display: 'flex',
    flex: '1 1 auto',
    alignItems: 'center',
    justifyContent: 'center',
    width: '100%',
    padding: 'var(--brainid-space-8) 0'
  }),
  cardWrap: css({
    width: '100%',
    maxWidth: 480
  }),
  card: css({
    position: 'relative',
    width: '100%',
    padding: 'clamp(24px, 4vw, 40px)',
    overflow: 'hidden',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-xl)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-panel)',
    '&::before': {
      position: 'absolute',
      top: 0,
      right: 0,
      left: 0,
      height: 4,
      background:
        'linear-gradient(90deg, var(--brainid-accent), color-mix(in srgb, var(--brainid-accent) 30%, transparent))',
      content: "''"
    },
    '@media (max-width: 480px)': {
      padding: 'var(--brainid-space-6)'
    }
  }),
  appHeader: css({
    display: 'flex',
    alignItems: 'center',
    gap: 'var(--brainid-space-4)',
    minWidth: 0
  }),
  appIcon: css({
    flexShrink: 0,
    overflow: 'hidden',
    border: '1px solid var(--brainid-border)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface-sunken)',
    color: 'var(--brainid-accent-text)',
    fontSize: 26
  }),
  appIdentity: css({
    minWidth: 0
  }),
  appName: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 17,
    fontWeight: 600,
    lineHeight: 1.4,
    overflowWrap: 'anywhere'
  }),
  appCode: css({
    marginTop: 2,
    color: 'var(--brainid-text-tertiary)',
    fontSize: 12,
    lineHeight: 1.4,
    overflowWrap: 'anywhere'
  }),
  title: css({
    margin: 'var(--brainid-space-4) 0 0',
    color: 'var(--brainid-text)',
    fontSize: 'clamp(24px, 3vw, 28px)',
    fontWeight: 600,
    letterSpacing: '-0.02em',
    lineHeight: 1.3
  }),
  description: css({
    margin: 'var(--brainid-space-2) 0 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    lineHeight: 1.6
  }),
  account: css({
    display: 'flex',
    alignItems: 'center',
    gap: 'var(--brainid-space-3)',
    marginTop: 'var(--brainid-space-6)',
    padding: 'var(--brainid-space-3) var(--brainid-space-4)',
    border: '1px solid var(--brainid-border)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface-subtle)'
  }),
  accountInfo: css({
    display: 'flex',
    flex: '1 1 auto',
    flexDirection: 'column',
    gap: 2,
    minWidth: 0
  }),
  accountName: css({
    color: 'var(--brainid-text)',
    fontSize: 14,
    fontWeight: 600,
    lineHeight: 1.45,
    overflowWrap: 'anywhere'
  }),
  accountUsername: css({
    color: 'var(--brainid-text-secondary)',
    fontSize: 12,
    lineHeight: 1.45,
    overflowWrap: 'anywhere'
  }),
  switchButton: css({
    flexShrink: 0,
    height: 'auto',
    paddingInline: 0,
    fontSize: 13,
    fontWeight: 600
  }),
  permissions: css({
    marginTop: 'var(--brainid-space-6)'
  }),
  sectionTitle: css({
    margin: '0 0 var(--brainid-space-3)',
    color: 'var(--brainid-text)',
    fontSize: 13,
    fontWeight: 600,
    lineHeight: 1.5
  }),
  scopeList: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-2)',
    margin: 0,
    padding: 0,
    listStyle: 'none'
  }),
  scopeItem: css({
    display: 'flex',
    alignItems: 'flex-start',
    gap: 'var(--brainid-space-3)',
    minWidth: 0
  }),
  scopeIcon: css({
    display: 'inline-flex',
    flexShrink: 0,
    alignItems: 'center',
    justifyContent: 'center',
    width: 20,
    height: 20,
    marginTop: 1,
    borderRadius: 'var(--brainid-radius-pill)',
    backgroundColor: 'var(--brainid-accent-soft)',
    color: 'var(--brainid-accent-text)',
    fontSize: 11
  }),
  scopeText: css({
    color: 'var(--brainid-text)',
    fontSize: 14,
    lineHeight: 1.55,
    overflowWrap: 'anywhere'
  }),
  actions: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-3)',
    marginTop: 'var(--brainid-space-6)'
  }),
  approveButton: css({
    height: 48,
    borderRadius: 'var(--brainid-radius-pill)',
    fontWeight: 600,
    boxShadow: 'none'
  }),
  denyButton: css({
    height: 48,
    borderRadius: 'var(--brainid-radius-pill)',
    fontWeight: 600,
    boxShadow: 'none'
  }),
  loading: css({
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    gap: 'var(--brainid-space-4)',
    padding: 'var(--brainid-space-12) 0'
  }),
  loadingText: css({
    color: 'var(--brainid-text-secondary)',
    fontSize: 13,
    lineHeight: 1.5
  }),
  status: css({
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    padding: 'var(--brainid-space-3) 0',
    textAlign: 'center'
  }),
  statusIcon: css({
    display: 'inline-flex',
    alignItems: 'center',
    justifyContent: 'center',
    width: 64,
    height: 64,
    marginBottom: 'var(--brainid-space-4)',
    borderRadius: 'var(--brainid-radius-pill)',
    backgroundColor: 'var(--brainid-surface-sunken)',
    color: 'var(--brainid-text-secondary)',
    fontSize: 28,
    '@media (max-width: 480px)': {
      width: 56,
      height: 56,
      fontSize: 24
    }
  }),
  statusIconError: css({
    backgroundColor: 'color-mix(in srgb, var(--brainid-error) 12%, transparent)',
    color: 'var(--brainid-error-text)'
  }),
  statusIconWarning: css({
    backgroundColor: 'color-mix(in srgb, var(--brainid-warning) 16%, transparent)',
    color: 'var(--brainid-warning-text)'
  }),
  statusTitle: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 'clamp(22px, 3vw, 26px)',
    fontWeight: 600,
    letterSpacing: '-0.02em',
    lineHeight: 1.3
  }),
  statusDescription: css({
    maxWidth: 360,
    margin: 'var(--brainid-space-2) 0 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    lineHeight: 1.6,
    overflowWrap: 'anywhere'
  }),
  statusActions: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-3)',
    width: '100%',
    marginTop: 'var(--brainid-space-6)'
  }),
  footer: css({
    position: 'relative',
    zIndex: 2,
    display: 'flex',
    flexWrap: 'wrap',
    justifyContent: 'center',
    gap: 'var(--brainid-space-2) var(--brainid-space-4)',
    padding: 'var(--brainid-space-4) var(--brainid-space-4) 0',
    color: token.colorTextSecondary,
    fontSize: 12,
    lineHeight: 1.6
  })
}));
