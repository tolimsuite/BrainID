import { useTranslation } from '@brainid/site-i18n/react';
import { Collapse, Typography } from 'antd';
import { Collapse as CollapseComponent } from 'antd';
import dayjs from 'dayjs';
import type { ReactElement } from 'react';

import type { AuditList, AuditTarget } from '../../data';
import { EventStatus } from '../../data';
import useStyles from './style';

const { Text } = Typography;

export interface ExpandedCardProps {
  record: AuditList;
  index: number;
  type: 'user' | 'admin';
}

const outputRecord = (text?: string): string => {
  if (!text || text === 'null' || text === '-' || text === 'undefined') {
    return '-';
  }
  return text;
};

export const ExpandedCard = ({ record }: ExpandedCardProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const userTypeLabel =
    record.userType === 'admin'
      ? t('pages.audit.columns.user_type.admin')
      : t('pages.audit.columns.user_type.user');

  const targetItems = (record.targets ?? []).map((target: AuditTarget) => {
    if (target.name) {
      return {
        label: target.name,
        key: target.id ?? target.type ?? '',
        className: styles.expandedCardPanel,
        children: (
          <div className={styles.expandedCardPanelContent}>
            <p>
              {t('pages.audit.columns.event_object.id')}
              {target.id}
            </p>
            <p>
              {t('pages.audit.columns.event_object.type')}
              {target.typeName}
            </p>
          </div>
        )
      };
    }
    return {
      label: target.typeName,
      key: target.type ?? '',
      className: styles.expandedCardPanel,
      children: (
        <div className={styles.expandedCardPanelContent}>
          <p>
            {t('pages.audit.columns.event_object.type')}
            {target.typeName}
          </p>
        </div>
      )
    };
  });

  return (
    <div className={styles.expandedCard}>
      <div className={styles.expandedCardLineUser}>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.user_id')}
          </span>
          <span className={styles.expandedCardLabel}>
            <Typography.Paragraph
              style={{ marginBottom: 0 }}
              className={styles.expandedCardContent}
              copyable
            >
              {outputRecord(record.userId)}
            </Typography.Paragraph>
          </span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.username')}
          </span>
          <span className={styles.expandedCardContent}>{outputRecord(record.username)}</span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.user_type')}
          </span>
          <span className={styles.expandedCardContent}>{userTypeLabel}</span>
        </div>
      </div>
      <div className={styles.expandedCardLineGeo}>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.device_type')}
          </span>
          <span className={styles.expandedCardContent}>
            {record.userAgent?.deviceType || '-'}
          </span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.operate_system')}
          </span>
          <span className={styles.expandedCardContent}>{record.userAgent?.platform || '-'}</span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.client_ip')}
          </span>
          <span className={styles.expandedCardContent}>{record.geoLocation?.ip || '-'}</span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.browser')}
          </span>
          <span className={styles.expandedCardContent}>{record.userAgent?.browser || '-'}</span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.country')}
          </span>
          <span className={styles.expandedCardContent}>
            {record.geoLocation?.countryName || '-'}
          </span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.province')}
          </span>
          <span className={styles.expandedCardContent}>
            {record.geoLocation?.provinceName || '-'}
          </span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.city')}
          </span>
          <span className={styles.expandedCardContent}>{record.geoLocation?.cityName || '-'}</span>
        </div>
      </div>
      <div className={styles.expandedCardLineEvent}>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.event_time')}
          </span>
          <span className={styles.expandedCardContent}>
            <Text style={{ maxWidth: '100%' }} ellipsis>
              {dayjs(record.eventTime).format('YYYY-MM-DD HH:mm:ss')}
            </Text>
          </span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.event_type')}
          </span>
          <span className={styles.expandedCardContent}>{record.eventType}</span>
        </div>
        <div className={styles.expandedCardEachLine}>
          <span className={styles.expandedCardLabel}>
            {t('pages.audit.columns.event_status')}
          </span>
          <span className={styles.expandedCardContent}>
            {record.eventStatus === EventStatus.success && (
              <span style={{ color: '#87d068' }}>{t('app.success')}</span>
            )}
            {record.eventStatus === EventStatus.fail && (
              <span style={{ color: '#e54545' }}>{t('app.fail')}</span>
            )}
          </span>
        </div>
      </div>
      {record.targets && record.targets.length > 0 && (
        <div className={styles.expandedCardTarget}>
          <div className={styles.expandedCardEachLine}>
            <CollapseComponent
              ghost
              items={[
                {
                  key: '1',
                  label: t('pages.audit.columns.event_object'),
                  className: styles.expandedCardPanel,
                  children: targetItems.map((item) => (
                    <Collapse ghost key={item.key} items={[item]} />
                  ))
                }
              ]}
            />
          </div>
        </div>
      )}
    </div>
  );
};

export default ExpandedCard;
