import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { Alert, Card } from 'antd';
import type { ReactElement } from 'react';

import { Brand } from '../../components/brand';
import useStyles from './style';

export const WorkplacePage = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();

  return (
    <div className={styles.page}>
      <div className={styles.header}>
        <Brand />
      </div>
      <PageContainer title={t('menu.workplace')}>
        <Card>
          <Alert banner description={t('pages.workplace.welcome')} type="success" />
        </Card>
      </PageContainer>
    </div>
  );
};

export default WorkplacePage;
