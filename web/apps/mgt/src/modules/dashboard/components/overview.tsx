import {
  AppstoreOutlined,
  RocketOutlined,
  SafetyCertificateOutlined,
  TeamOutlined
} from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal } from '@brainid/site-motion';
import { AnimatedNumber } from '@brainid/site-motion/gsap';
import { Card, Col, Row, Skeleton } from 'antd';
import { createStyles } from 'antd-style';
import { useEffect, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { fetchOverview } from '../requests';

const useStyles = createStyles(({ css }) => ({
  grid: css({
    marginBottom: 24
  }),
  reveal: css({
    height: '100%'
  }),
  card: css({
    height: '100%',
    borderRadius: 'var(--brainid-radius-lg)',
    border: '1px solid var(--brainid-border-subtle)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)'
  }),
  featured: css({
    borderColor: 'var(--brainid-accent-border)',
    background:
      'linear-gradient(135deg, var(--brainid-accent-soft) 0%, var(--brainid-surface) 76%)'
  }),
  top: css({
    display: 'flex',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    gap: 16,
    '@media (max-width: 575px)': {
      gap: 8
    }
  }),
  label: css({
    color: 'var(--brainid-text-secondary)',
    fontSize: 13,
    lineHeight: 1.5,
    '@media (max-width: 575px)': {
      fontSize: 12
    }
  }),
  icon: css({
    display: 'grid',
    placeItems: 'center',
    flex: '0 0 auto',
    width: 40,
    height: 40,
    borderRadius: 13,
    background: 'var(--brainid-accent-soft)',
    color: 'var(--brainid-accent-text)',
    fontSize: 18,
    '@media (max-width: 575px)': {
      width: 32,
      height: 32,
      borderRadius: 10,
      fontSize: 15
    }
  }),
  featuredIcon: css({
    background: 'var(--brainid-accent)',
    color: 'var(--brainid-text-inverse)'
  }),
  value: css({
    marginTop: 16,
    color: 'var(--brainid-text)',
    fontSize: 32,
    fontWeight: 600,
    fontVariantNumeric: 'tabular-nums',
    letterSpacing: '-0.025em',
    lineHeight: 1.15,
    '@media (max-width: 575px)': {
      marginTop: 12,
      fontSize: 26
    }
  })
}));

interface OverviewMetric {
  key: 'todayAuthnCount' | 'idpCount' | 'userCount' | 'appCount';
  labelKey: string;
  icon: ReactNode;
}

const METRICS: OverviewMetric[] = [
  {
    key: 'todayAuthnCount',
    labelKey: 'today_authn_count',
    icon: <SafetyCertificateOutlined aria-hidden="true" />
  },
  { key: 'idpCount', labelKey: 'idp_count', icon: <RocketOutlined aria-hidden="true" /> },
  { key: 'userCount', labelKey: 'user_count', icon: <TeamOutlined aria-hidden="true" /> },
  { key: 'appCount', labelKey: 'app_count', icon: <AppstoreOutlined aria-hidden="true" /> }
];

export const Overview = (): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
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
    <Row className={styles.grid} gutter={[16, 16]}>
      {METRICS.map((metric, index) => {
        const rawValue = data?.[metric.key];
        const numericValue = rawValue === undefined ? 0 : Number(String(rawValue).replace(/,/g, ''));
        return (
          <Col key={metric.key} xs={12} sm={12} xl={6}>
            <Reveal className={styles.reveal} delay={index * 0.04}>
              <Card
                className={cx(styles.card, index === 0 && styles.featured)}
                styles={{ body: { padding: 'clamp(16px, 2vw, 24px)' } }}
              >
                <div className={styles.top}>
                  <span className={styles.label}>
                    {t(`pages.dashboard.analysis.overview.${metric.labelKey}`)}
                  </span>
                  <span className={cx(styles.icon, index === 0 && styles.featuredIcon)}>
                    {metric.icon}
                  </span>
                </div>
                <div className={styles.value}>
                  {loading ? (
                    <Skeleton.Input active size="small" style={{ minWidth: 72, width: 72 }} />
                  ) : Number.isFinite(numericValue) ? (
                    <AnimatedNumber value={numericValue} duration={0.6} />
                  ) : (
                    rawValue ?? 0
                  )}
                </div>
              </Card>
            </Reveal>
          </Col>
        );
      })}
    </Row>
  );
};

export default Overview;
