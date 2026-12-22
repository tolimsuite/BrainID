import { createStyles } from 'antd-style';

export default createStyles(({ token, css }) => ({
  divider: css({
    margin: `${token.marginSM}px 0 ${token.marginLG}px`
  }),
  softPanel: css({
    marginTop: token.marginMD,
    padding: token.paddingLG,
    backgroundColor: token.colorFillQuaternary,
    borderRadius: token.borderRadiusSM
  }),
  hint: css({
    marginTop: token.marginSM,
    marginBottom: 0,
    color: token.colorTextSecondary
  }),
  subjectRow: css({
    display: 'flex',
    alignItems: 'flex-start',
    gap: token.marginSM,
    marginBottom: token.margin
  }),
  subjectType: css({
    flex: '0 0 22%',
    minWidth: 150,
    maxWidth: 260,
    marginBottom: 0
  }),
  subjectIds: css({
    flex: 1,
    minWidth: 0,
    marginBottom: 0
  }),
  removeSubject: css({
    flex: 'none',
    alignSelf: 'center'
  }),
  regionFooter: css({
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: token.marginSM
  }),
  mfaHelp: css({
    display: 'flex',
    flexDirection: 'column',
    gap: token.marginXXS,
    marginTop: token.marginXS
  })
}));
