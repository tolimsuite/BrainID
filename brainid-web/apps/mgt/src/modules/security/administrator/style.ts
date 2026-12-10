import { createStyles } from 'antd-style';

export const useStyles = createStyles(({ css, prefixCls }) => {
  return {
    main: css({
      [`.${prefixCls}-form-item-control-input`]: {
        width: '100%'
      }
    })
  };
});
