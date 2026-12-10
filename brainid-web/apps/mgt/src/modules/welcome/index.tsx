import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { Card, Typography } from 'antd';
import type { ReactElement } from 'react';

const { Paragraph } = Typography;

export const WelcomePage = (): ReactElement => {
  const t = useTranslation();

  return (
    <PageContainer title={t('menu.welcome')}>
      <Card>
        <Typography.Title level={4} style={{ marginTop: 0 }}>
          {t('pages.welcome.title')}
        </Typography.Title>
        <Paragraph type="secondary" style={{ marginBottom: 0 }}>
          {t('pages.welcome.description')}
        </Paragraph>
      </Card>
    </PageContainer>
  );
};

export default WelcomePage;
