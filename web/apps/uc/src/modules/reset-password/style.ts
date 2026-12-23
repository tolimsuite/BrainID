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
    padding: '12px 0',
    backgroundColor: token.colorBgLayout,
    backgroundImage: "url('/ui-assets/Screen.svg')",
    backgroundRepeat: 'no-repeat',
    backgroundPosition: 'center',
    backgroundSize: 'cover',
    backgroundAttachment: 'fixed'
  }),
  brand: css({
    position: 'absolute',
    top: 24,
    left: 32,
    zIndex: 1
  }),
  card: css({
    display: 'flex',
    flexDirection: 'column',
    padding: 32,
    maxWidth: '100%',
    backgroundColor: token.colorBgContainer,
    borderRadius: token.borderRadiusLG,
    boxShadow: token.boxShadowSecondary
  }),
  main: css({
    width: 360
  }),
  title: css({
    marginBottom: 8,
    color: token.colorTextHeading,
    fontSize: token.fontSizeHeading4,
    fontWeight: 600
  }),
  description: css({
    marginBottom: 24,
    color: token.colorTextSecondary,
    fontSize: token.fontSize
  }),
  loading: css({
    display: 'flex',
    justifyContent: 'center',
    padding: `${token.paddingXL}px 0`
  })
}));
