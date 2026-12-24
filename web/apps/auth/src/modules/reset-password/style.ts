import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  container: css({
    position: 'relative',
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: '100vh',
    overflow: 'auto',
    padding: '24px 16px',
    backgroundColor: token.colorBgLayout
  }),
  utility: css({
    position: 'absolute',
    top: 19,
    right: 32,
    zIndex: 20,
    '@media (max-width: 480px)': {
      top: 15,
      right: 20
    }
  }),
  brand: css({
    position: 'absolute',
    top: 24,
    left: 32,
    zIndex: 1,
    '@media (max-width: 480px)': {
      top: 20,
      left: 20
    }
  }),
  card: css({
    display: 'flex',
    flexDirection: 'column',
    width: 'min(100%, 424px)',
    padding: 'clamp(24px, 4vw, 36px)',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-xl)',
    backgroundColor: token.colorBgContainer,
    boxShadow: 'var(--brainid-shadow-panel)',
    '@media (max-width: 480px)': {
      padding: 24,
      borderRadius: 20
    }
  }),
  main: css({
    width: '100%'
  }),
  title: css({
    margin: '0 0 8px',
    color: token.colorTextHeading,
    fontSize: 26,
    fontWeight: 600,
    letterSpacing: '-0.02em',
    lineHeight: 1.25
  }),
  description: css({
    margin: '0 0 24px',
    color: token.colorTextSecondary,
    fontSize: token.fontSize,
    lineHeight: 1.6
  }),
  loading: css({
    display: 'flex',
    justifyContent: 'center',
    padding: '48px 0'
  })
}));
