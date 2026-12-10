import classnames from 'classnames';
import { useEffect } from 'react';
import type { ReactElement } from 'react';

import { injectIconFontSprite } from './inject';
import useStyle from './style';

export interface IconFontProps {
  name: string;
  className?: string;
}

const prefixCls = 'brainid-icon';

export const IconFont = ({ name, className }: IconFontProps): ReactElement => {
  const { wrapSSR, hashId } = useStyle(prefixCls);

  useEffect(() => {
    injectIconFontSprite();
  }, []);

  return wrapSSR(
    <svg className={className || classnames(`${prefixCls}`, hashId)} aria-hidden="true">
      <use xlinkHref={`#${name}`} />
    </svg>
  );
};

export default IconFont;
