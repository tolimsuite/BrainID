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
    backgroundColor: '#f5f8ff',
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
    boxShadow: '0 0 24px 0 rgba(0, 0, 0, 0.1)'
  }),
  main: css({
    width: 328
  }),
  title: css({
    marginBottom: 16,
    color: token.colorTextHeading,
    fontSize: token.fontSizeHeading4,
    fontWeight: 600
  }),
  loading: css({
    display: 'flex',
    justifyContent: 'center',
    padding: `${token.paddingXL}px 0`
  }),
  other: css({
    marginTop: token.marginLG,
    color: token.colorTextTertiary,
    fontSize: token.fontSize,
    textAlign: 'center',
    '&::before': {
      margin: '0 11px',
      color: token.colorSplit,
      content: "'——'"
    },
    '&::after': {
      margin: '0 11px',
      color: token.colorSplit,
      content: "'——'"
    }
  }),
  otherContent: css({
    display: 'flex',
    flexWrap: 'wrap',
    justifyContent: 'center',
    marginTop: 12
  }),
  otherAvatar: css({
    backgroundColor: token.colorBgContainer,
    border: `1px solid ${token.colorSplit}`,
    color: token.colorPrimary,
    '> img': {
      display: 'block',
      width: '100%',
      height: '100%',
      objectFit: 'contain'
    },
    '& svg': {
      width: 28,
      height: 28,
      fill: 'currentColor'
    }
  })
}));
