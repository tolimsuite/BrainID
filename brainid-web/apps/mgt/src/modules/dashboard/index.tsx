import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { GridContent } from '@ant-design/pro-components';
import { Col, Row } from 'antd';
import type { ReactElement } from 'react';

import { AppVisitRank } from './components/app-visit-rank';
import { AuthnQuantity } from './components/authn-quantity';
import { AuthnZone } from './components/authn-zone';
import { HotAuthnProvider } from './components/hot-authn-provider';
import { Overview } from './components/overview';

const colProps = {
  xs: 24,
  sm: 24,
  md: 24,
  lg: 12,
  xl: 12
};

export const DashboardPage = (): ReactElement => {
  const t = useTranslation();

  return (
    <PageContainer title={t('menu.dashboard')}>
      <GridContent>
        <Overview />
        <Row gutter={[24, 24]}>
          <Col {...colProps} style={{ marginBottom: 24 }}>
            <AuthnQuantity />
          </Col>
          <Col {...colProps} style={{ marginBottom: 24 }}>
            <AppVisitRank />
          </Col>
        </Row>
        <Row gutter={[24, 24]}>
          <Col {...colProps} style={{ marginBottom: 24 }}>
            <HotAuthnProvider />
          </Col>
          <Col {...colProps} style={{ marginBottom: 24 }}>
            <AuthnZone />
          </Col>
        </Row>
      </GridContent>
    </PageContainer>
  );
};

export default DashboardPage;
