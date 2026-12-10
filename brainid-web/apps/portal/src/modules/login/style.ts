import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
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
