import { useTranslation } from '@brainid/site-i18n/react';
import { Modal } from 'antd';
import { useEffect, useRef } from 'react';
import type { ReactElement } from 'react';

import { getPageQuery } from '../../utils';
import { buildLoginHref } from './model';
import { redirectTo } from './requests';

export const SessionExpiredPage = (): ReactElement => {
  const t = useTranslation();
  const shown = useRef(false);

  useEffect(() => {
    if (shown.current) {
      return;
    }
    shown.current = true;
    Modal.warning({
      title: t('pages.session-expired.title'),
      content: t('pages.session-expired.content'),
      okText: t('pages.session-expired.okText'),
      okType: 'danger',
      okCancel: false,
      maskClosable: false,
      onOk: () => {
        const { redirect_uri } = getPageQuery();
        redirectTo(
          buildLoginHref(
            redirect_uri,
            `${window.location.protocol}//${window.location.host}/`
          )
        );
      }
    });
  }, [t]);

  return <></>;
};

export default SessionExpiredPage;
