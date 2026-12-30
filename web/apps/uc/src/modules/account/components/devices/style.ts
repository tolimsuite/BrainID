import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  root: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-4)'
  }),
  toolbar: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 'var(--brainid-space-3)'
  }),
  alert: css({
    flex: '1 1 320px',
    minWidth: 0
  }),
  tableWrap: css({
    width: '100%',
    overflow: 'hidden'
  }),
  stack: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 'var(--brainid-space-1)',
    color: token.colorText
  }),
  inline: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'baseline',
    gap: 'var(--brainid-space-1) var(--brainid-space-2)'
  }),
  accent: css({
    color: 'var(--brainid-accent-text)'
  }),
  relative: css({
    color: token.colorTextTertiary,
    fontSize: token.fontSizeSM
  }),
  token: css({
    display: 'inline-block',
    maxWidth: 160,
    verticalAlign: 'middle',
    fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Consolas, monospace'
  }),
  muted: css({
    color: token.colorTextTertiary
  }),
  currentButton: css({
    borderColor: 'var(--brainid-accent-border)',
    color: 'var(--brainid-accent-text)',
    backgroundColor: 'var(--brainid-accent-faint)'
  }),
  statePanel: css({
    padding: 'var(--brainid-space-8) var(--brainid-space-4)',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface-subtle)'
  })
}));
