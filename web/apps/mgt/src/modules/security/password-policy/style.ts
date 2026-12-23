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
  historyPasswordCheckCount: {
    padding: '15px !important',
    backgroundColor: token.colorFillAlter
  },
  passwordComplexity: {
    [`.${prefixCls}-pro-field-radio-vertical .${prefixCls}-radio-wrapper`]: {
      display: 'flex',
      alignItems: 'center',
      height: '30px',
      marginBottom: '5px',
      lineHeight: '30px'
    }
  }
}));

export default useStyles;
