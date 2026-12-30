import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  root: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-4)'
  }),
  tableWrap: css({
    width: '100%',
    overflow: 'hidden'
  }),
  appCell: css({
    display: 'flex',
    alignItems: 'center',
    gap: 'var(--brainid-space-3)',
    minWidth: 0
  }),
  appIcon: css({
    flex: 'none',
    backgroundColor: 'var(--brainid-accent-soft)',
    color: 'var(--brainid-accent-text)',
    fontSize: 14,
    fontWeight: 600
  }),
  appName: css({
    minWidth: 0,
    overflow: 'hidden',
    color: token.colorText,
    fontWeight: 500,
    textOverflow: 'ellipsis',
    whiteSpace: 'nowrap'
  }),
  stack: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-1)',
    color: token.colorText
  }),
  accent: css({
    color: 'var(--brainid-accent-text)'
  }),
  relativeTime: css({
    color: 'var(--brainid-accent-text)',
    fontSize: token.fontSizeSM
  }),
  statusSuccess: css({
    color: 'var(--brainid-success-text)',
    fontSize: token.fontSizeSM,
    fontWeight: 500
  }),
  statusFail: css({
    color: 'var(--brainid-error-text)',
    fontSize: token.fontSizeSM,
    fontWeight: 500
  }),
  statusMuted: css({
    color: token.colorTextTertiary,
    fontSize: token.fontSizeSM
  }),
  muted: css({
    color: token.colorTextTertiary
  }),
  statePanel: css({
    padding: 'var(--brainid-space-8) var(--brainid-space-4)',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface-subtle)'
  })
}));
