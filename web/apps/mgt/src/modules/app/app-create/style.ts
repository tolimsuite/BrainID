import { createStyles } from 'antd-style';

const useStyles = createStyles(({ token, prefixCls }) => {
  const prefixClassName = '.brainid-create-app';
  return {
    main: {
      [`${prefixClassName}`]: {
        border: 'none',
        borderRadius: token.borderRadius,
        [`&-item-card`]: {
          [`.${prefixCls}-card-body`]: {
            padding: '16px !important',
            background: '#f7f8fa',
            borderRadius: token.borderRadius
          }
        },
        [`&-item-content-wrapper`]: {
          display: 'flex'
        },
        [`&-item-avatar`]: {
          width: '54px',
          height: '54px',
          borderRadius: '4px',
          marginRight: '5px',
          [`.${prefixCls}-avatar`]: {
            width: '54px !important',
            height: '54px !important',
            display: 'flex',
            alignItems: 'center',
            borderRadius: '4px',
            '> img': {
              height: 'auto'
            }
          }
        },
        [`&-item-content`]: {
          display: 'flex',
          flexDirection: 'column',
          fontSize: '16px',
          minWidth: 0,
          [`&-title`]: {
            fontWeight: 500,
            color: '#293350',
            marginTop: '4px',
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            whiteSpace: 'nowrap'
          },
          [`&-desc`]: {
            marginTop: '12px'
          }
        }
      }
    }
  };
});

export default useStyles;
