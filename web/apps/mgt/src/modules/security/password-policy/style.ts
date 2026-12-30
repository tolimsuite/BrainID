import { createStyles } from 'antd-style';

const useStyles = createStyles(({ prefixCls, token }) => ({
  expirationDate: {
    [`.${prefixCls}-form-item-control-input-content`]: {
      display: 'flex',
      alignItems: 'center'
    },
    marginBottom: '0 !important'
  },
  passwordLength: {
    marginBottom: '0px !important'
  },
  historyPasswordCheck: {
    marginBottom: '0px !important'
  },
  historyPasswordCheckCountRow: {
    marginBottom: token.marginMD
  },
  historyPasswordCheckCount: {
    padding: token.paddingMD,
    backgroundColor: token.colorFillAlter
  },
  passwordComplexity: {
    [`.${prefixCls}-radio-group`]: {
      display: 'flex',
      flexDirection: 'column',
      gap: token.marginXXS
    },
    [`.${prefixCls}-radio-wrapper`]: {
      marginInlineEnd: 0
    }
  },
  softPanel: {
    marginTop: token.marginMD,
    padding: token.paddingLG,
    backgroundColor: token.colorFillQuaternary,
    borderRadius: token.borderRadiusSM
  },
  subjectRow: {
    display: 'flex',
    alignItems: 'flex-start',
    gap: token.marginSM,
    marginBottom: token.margin
  },
  subjectType: {
    flex: '0 0 22%',
    minWidth: 150,
    maxWidth: 260,
    marginBottom: 0
  },
  subjectIds: {
    flex: 1,
    minWidth: 0,
    marginBottom: 0
  },
  removeSubject: {
    flex: 'none',
    alignSelf: 'center'
  },
  dangerLink: {
    color: token.colorError
  },
  disabledLink: {
    color: token.colorTextDisabled,
    cursor: 'not-allowed'
  }
}));

export default useStyles;
