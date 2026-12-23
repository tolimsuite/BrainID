import { useTranslation } from '@brainid/site-i18n/react';
import { Button } from 'antd';
import classnames from 'classnames';
import type { ReactElement, ReactNode } from 'react';

import useStyle from './style';

const prefixCls = 'brainid-title-wrapper';

export type IProps = {
  title: ReactNode;
  aside?: ReactNode;
  size?: 'h1' | 'h2' | 'h3';
  hasBack?: boolean;
  onBack?: () => void;
};

const fontsize = {
  h1: '30px',
  h2: '20px',
  h3: '16px'
};

export const Title = (props: IProps): ReactElement => {
  const { aside = null, hasBack = false, title, size = 'h1', onBack } = props;
  const { wrapSSR, hashId } = useStyle(prefixCls);
  const t = useTranslation();

  const style = {
    fontSize: fontsize[size]
  };

  const handleBack = () => {
    if (onBack) {
      onBack();
      return;
    }
    window.history.back();
  };

  return wrapSSR(
    <div className={classnames(`${prefixCls}`, hashId)}>
      <div className={classnames(`${prefixCls}-title`, hashId)} style={style}>
        <span>{title}</span>
        {hasBack && (
          <Button
            size="small"
            onClick={handleBack}
            className={classnames(`${prefixCls}-title-back-btn`, hashId)}
          >
            {t('components.title.back')}
          </Button>
        )}
      </div>
      <div>{aside}</div>
    </div>
  );
};
export default Title;
