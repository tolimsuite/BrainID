import { createStyles } from 'antd-style';

const prefixCls = 'setting-mail-template';

export const useStyles = createStyles(({ prefixCls: antPrefix }) => {
  const antCls = `.${antPrefix}`;
  const prefix = `.${prefixCls}`;
  return {
    main: {
      [prefix]: {
        '&-title': {
          marginTop: 0,
          marginBottom: 0,
          fontSize: 16
        },
        [`${antCls}-card-head`]: {
          borderBottom: 'none'
        },
        [`${antCls}-card-head-title`]: {
          padding: '24px 0',
          lineHeight: '32px'
        },
        [`${antCls}-card-extra`]: {
          padding: '24px 0'
        },
        [`${antCls}-list-pagination`]: {
          marginTop: 24
        },
        [`${antCls}-list-item-action`]: {
          marginInlineStart: 15
        }
      }
    }
  };
});

export default useStyles;
