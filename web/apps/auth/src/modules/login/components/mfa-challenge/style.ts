import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  wrapper: css({
    display: 'flex',
    flexDirection: 'column',
    gap: token.marginMD
  }),
  heading: css({
    display: 'flex',
    alignItems: 'center',
    gap: token.marginXS,
    color: token.colorTextHeading,
    fontSize: token.fontSizeHeading4,
    fontWeight: 600
  }),
  description: css({
    margin: 0,
    color: token.colorTextSecondary,
    lineHeight: 1.6
  }),
  section: css({
    display: 'flex',
    flexDirection: 'column',
    gap: token.marginSM
  }),
  hint: css({
    margin: 0,
    color: token.colorTextSecondary,
    lineHeight: 1.6
  }),
  codeValue: css({
    wordBreak: 'break-all'
  }),
  actions: css({
    display: 'flex',
    gap: token.marginSM
  }),
  setupBox: css({
    padding: token.paddingSM,
    backgroundColor: token.colorFillAlter,
    borderRadius: token.borderRadiusLG,
    border: `1px solid ${token.colorBorderSecondary}`
  }),
  formItem: css({
    marginBottom: 0
  })
}));
