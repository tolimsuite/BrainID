import { CloseCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { ThemeToggle } from '@brainid/site-ui';
import { Button, Result, Typography } from 'antd';
import type { ReactElement } from 'react';

import { LocaleSwitch } from '../../../components/locale-switch';
import useStyles from '../style';

export interface ErrorCardProps {
  status: '403' | '404' | 'error';
  title: string;
  description: string;
  code?: string;
}

export const ErrorCard = ({ status, title, description, code }: ErrorCardProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();

  return (
    <main className={styles.container}>
      <div className={styles.actions}>
        <ThemeToggle />
        <LocaleSwitch inline compact />
      </div>
      <Reveal className={styles.card} delay={0.06}>
        <Result
          icon={
            status === '404' ? (
              <span className={styles.code404}>404</span>
            ) : status === '403' ? (
              <span className={styles.code403}>403</span>
            ) : (
              <CloseCircleFilled className={styles.errorIcon} />
            )
          }
          title={title}
          subTitle={description}
          extra={
            status === '403' ? (
              <a href="/account">
                <Button type="primary" size="large">
                  {t('error.backToHome')}
                </Button>
              </a>
            ) : (
              <a href="/oauth2/authorization/uc">
                <Button type="primary" size="large">
                  {t('error.backToLogin')}
                </Button>
              </a>
            )
          }
        />
        {code ? (
          <Typography.Text className={styles.code} type="secondary">
            {code}
          </Typography.Text>
        ) : null}
      </Reveal>
    </main>
  );
};
