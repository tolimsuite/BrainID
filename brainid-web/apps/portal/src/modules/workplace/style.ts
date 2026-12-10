import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  page: css({
    minHeight: '100vh',
    backgroundColor: token.colorBgBase
  }),
  header: css({
    display: 'flex',
    alignItems: 'center',
    height: 56,
    paddingInline: 24,
    backgroundColor: token.colorBgBase,
    borderBottom: `1px solid ${token.colorSplit}`
  })
}));
