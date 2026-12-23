import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  methodCard: css({
    height: '100%',
    borderColor: token.colorBorderSecondary,
    borderRadius: token.borderRadiusLG
  }),
  methodContent: css({
    display: 'flex',
    alignItems: 'center',
    gap: token.marginLG
  }),
  methodIcon: css({
    display: 'flex',
    flex: 'none',
    alignItems: 'center',
    justifyContent: 'center',
    width: 72,
    height: 72,
    '& img': {
      width: '100%',
      height: '100%',
      display: 'block'
    }
  }),
  methodBody: css({
    flex: 1,
    minWidth: 0
  }),
  methodTitle: css({
    display: 'flex',
    alignItems: 'center',
    gap: token.marginXS,
    color: token.colorText,
    fontSize: token.fontSizeHeading4,
    fontWeight: 500,
    lineHeight: 1.4
  }),
  methodDescription: css({
    marginTop: token.marginXS,
    marginBottom: '0 !important',
    color: token.colorTextSecondary,
    fontSize: token.fontSizeLG,
    lineHeight: 1.7
  })
}));