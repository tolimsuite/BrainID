import { omit } from '@brainid/site-utils';
import { Alert as AntdAlert } from 'antd';
import type { AlertProps as AntdAlertProps } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

export interface AlertProps extends Omit<AntdAlertProps, 'type'> {
  type?: 'success' | 'info' | 'warning' | 'error' | 'grey';
}

const useStyles = createStyles(({ css, prefixCls }) => ({
  grey: css({
    backgroundColor: '#f1f1f2',
    border: '1px solid #f1f1f2',
    [`.${prefixCls}-alert-icon`]: {
      color: 'rgb(107, 119, 133) !important'
    }
  })
}));

export const Alert = (props: AlertProps): ReactElement => {
  const { styles, cx } = useStyles();
  const { type, className } = props;

  if (type === 'grey') {
    return <AntdAlert {...omit(props, 'type', 'className')} className={cx(styles.grey, className)} />;
  }
  return <AntdAlert {...omit(props, 'type', 'className')} type={type} className={className} />;
};

export default Alert;
