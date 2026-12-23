import { createStyles } from 'antd-style';

const useStyle = createStyles(({ prefixCls }) => {
  const antCls = `.${prefixCls}`;
  const prefix = 'user-group-add-member';
  return {
    main: {
      [`.${prefix}`]: {
        [`&-table`]: {
          [`${antCls}-pro-card`]: {
            [`${antCls}-pro-card-body`]: {
              padding: '24px 0px 0px'
            }
          },
          [`${antCls}-pagination${antCls}-pagination`]: {
            marginBlock: '16px !important'
          }
        }
      }
    }
  };
});

export default useStyle;
