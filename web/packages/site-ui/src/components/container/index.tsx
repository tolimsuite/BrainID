import classnames from 'classnames';
import type { ReactElement, ReactNode } from 'react';

import useStyle from './style';

const prefixCls = 'brainid-container';

type IProps = {
  children: ReactNode;
  maxWidth?: number | string;
};

export const Container = (props: IProps): ReactElement => {
  const { children = null, maxWidth = 1000 } = props;
  const { wrapSSR, hashId } = useStyle(prefixCls);

  return wrapSSR(
    <div className={classnames(`${prefixCls}`, hashId)} style={{ maxWidth }}>
      {children}
    </div>
  );
};

export default Container;
