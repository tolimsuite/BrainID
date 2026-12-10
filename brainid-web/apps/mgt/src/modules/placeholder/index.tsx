import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { Empty } from 'antd';
import { history } from '@@/core/history';
import type { ReactElement } from 'react';

import { findMenuNameKey } from '@/menu';

export const PlaceholderPage = (): ReactElement => {
  const t = useTranslation();
  const nameKey = findMenuNameKey(history.location.pathname);

  return (
    <PageContainer title={nameKey ? t(nameKey) : undefined}>
      <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('app.coming-soon')} />
    </PageContainer>
  );
};

export default PlaceholderPage;
