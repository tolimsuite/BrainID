import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import type { ReactElement } from 'react';

import { UcHeader } from '../../components/uc-header';
import { AppsView } from './components/apps-view';
import useStyles from './style';

export const AppsPage = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();

  return (
    <div className={styles.page}>
      <UcHeader activeKey="apps" />
      <main className={styles.shell}>
        <Reveal className={styles.heading}>
          <h1 className={styles.title}>{t('menu.apps')}</h1>
          <p className={styles.description}>{t('page.apps.description')}</p>
        </Reveal>
        <AppsView />
      </main>
    </div>
  );
};

export default AppsPage;
