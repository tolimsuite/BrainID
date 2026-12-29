import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import { Col, Row } from 'antd';
import type { ReactElement } from 'react';
import { useCallback, useState } from 'react';

import OrgTree from './components/organization';
import UserList from './components/user';

const leftLayout = { xxl: 5, lg: 6, md: 24, sm: 24, xs: 24 };
const rightLayout = { xxl: 19, lg: 18, md: 24, sm: 24, xs: 24 };

export const User = (): ReactElement => {
  const t = useTranslation();
  const [organization, setOrganization] = useState<{ id: string; name: string }>();

  const treeOnSelect = useCallback((id: string, name: string): void => {
    setOrganization({ id, name });
  }, []);

  return (
    <PageContainer content={t('pages.account.user_list.desc')}>
      <Row gutter={[16, 16]}>
        <Col {...leftLayout} style={{ minHeight: '100%', overflow: 'auto' }}>
          <Reveal delay={0.04}>
            <OrgTree onSelect={treeOnSelect} />
          </Reveal>
        </Col>
        <Col {...rightLayout} style={{ minHeight: '100%', overflow: 'auto' }}>
          <Reveal delay={0.08}>
            <UserList organization={organization} />
          </Reveal>
        </Col>
      </Row>
    </PageContainer>
  );
};

export default (): ReactElement => <User />;
