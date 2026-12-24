import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  actions: css({
    position: 'fixed',
    top: 20,
    right: 24,
    zIndex: 20,
    display: 'flex',
    alignItems: 'center',
    gap: 4
  }),
  container: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: '100vh',
    padding: `${token.paddingSM}px 0`
  }),
  card: css({
    width: '100%',
    maxWidth: 480,
    padding: token.paddingXL,
    backgroundColor: token.colorBgContainer,
    borderRadius: token.borderRadiusLG,
    boxShadow: '0 0 24px 0 rgba(0, 0, 0, 0.1)'
  }),
  code404: css({
    display: 'inline-block',
    color: token.colorPrimary,
    fontSize: 64,
    fontWeight: 600,
    lineHeight: 1
  }),
  code403: css({
    display: 'inline-block',
    color: token.colorWarning,
    fontSize: 64,
    fontWeight: 600,
    lineHeight: 1
  }),
  errorIcon: css({
    color: token.colorError,
    fontSize: token.fontSizeHeading1
  }),
  code: css({
    display: 'block',
    marginTop: token.marginXS,
    textAlign: 'center',
    fontFamily: token.fontFamilyCode,
    color: token.colorTextSecondary
  })
}));
