import {
  AppstoreOutlined,
  RocketOutlined,
  SafetyCertificateOutlined,
  TeamOutlined
} from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { StatisticCard } from '@ant-design/pro-components';
import { Col, Row } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { fetchOverview } from '../requests';

const colProps = {
  xs: 24,
  sm: 12,
  md: 12,
  lg: 12,
  xl: 6,
  style: { marginBottom: 24 }
};

const iconStyle = {
  width: 46,
  height: 46,
  display: 'flex',
  alignItems: 'center',
  justifyContent: 'center',
  borderRadius: 21,
  color: '#1890FF',
  backgroundColor: 'rgba(0,145,255,0.10)',
  fontSize: 20
};

export const Overview = (): ReactElement => {
  const t = useTranslation();
  const [loading, setLoading] = useState(true);
  const [data, setData] = useState<{
    todayAuthnCount?: string;
    idpCount?: string;
    userCount?: string;
    appCount?: string;
  }>();

  useEffect(() => {
    let active = true;
    void fetchOverview()
      .then((result) => {
        if (active) {
          setData(result);
        }
      })
      .catch(() => undefined)
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <Row gutter={24}>
      <Col {...colProps}>
        <StatisticCard
          loading={loading}
          statistic={{
            title: t('pages.dashboard.analysis.overview.today_authn_count'),
            value: data?.todayAuthnCount ?? 0,
            icon: <SafetyCertificateOutlined style={iconStyle} />
          }}
        />
      </Col>
      <Col {...colProps}>
        <StatisticCard
          loading={loading}
          statistic={{
            title: t('pages.dashboard.analysis.overview.idp_count'),
            value: data?.idpCount ?? 0,
            icon: <RocketOutlined style={iconStyle} />
          }}
        />
      </Col>
      <Col {...colProps}>
        <StatisticCard
          loading={loading}
          statistic={{
            title: t('pages.dashboard.analysis.overview.user_count'),
            value: data?.userCount ?? 0,
            icon: <TeamOutlined style={iconStyle} />
          }}
        />
      </Col>
      <Col {...colProps}>
        <StatisticCard
          loading={loading}
          statistic={{
            title: t('pages.dashboard.analysis.overview.app_count'),
            value: data?.appCount ?? 0,
            icon: <AppstoreOutlined style={iconStyle} />
          }}
        />
      </Col>
    </Row>
  );
};

export default Overview;
