import { useTranslation } from '@brainid/site-i18n/react';
import { Flex, Result, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { Brand } from '../../components/brand';
import { fetchSessionStatus } from '../../requests';

export const HomePage = (): ReactElement => {
  const t = useTranslation();
  const [ready, setReady] = useState(false);

  useEffect(() => {
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (!status?.authenticated) {
          window.location.replace('/login');
          return;
        }
        setReady(true);
      })
      .catch(() => {
        if (active) {
          window.location.replace('/login');
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <Flex vertical align="center" justify="center" style={{ minHeight: '100vh' }}>
      {ready ? (
        <>
          <Brand />
          <Result
            status="success"
            title={t('pages.auth.signed_in')}
            subTitle={t('pages.auth.signed_in.desc')}
          />
        </>
      ) : (
        <Spin size="large" />
      )}
    </Flex>
  );
};

export default HomePage;
