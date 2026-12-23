import { createStyles } from 'antd-style';

const useStyles = createStyles(({ prefixCls }) => {
  const antCls = `.${prefixCls}`;
  const prefixClassName = '.app-list';
  return {
    main: {
      [`${prefixClassName}`]: {
        [`&-content`]: {
          marginInlineStart: '15px',
          '& > div': {
            marginInlineStart: '0'
          }
        },
        [`&-item-content`]: {
          flex: 'none',
          width: '100%'
        },
        [`${antCls}-avatar > img`]: {
          objectFit: 'fill'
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
        [`${antCls}-list-item-action`]: {
          marginInlineStart: '15px'
        },
        [`${antCls}-pro-list ${antCls}-pro-list-row`]: {
          paddingLeft: '10px',
          paddingRight: '10px'
        },
        [`${antCls}-pro-list-row-content`]: {
          flex: 0,
          margin: '0'
        }
      }
    }
  };
});

export default useStyles;
