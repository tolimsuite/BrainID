import { LoadingOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Tag, Tooltip, Typography } from 'antd';
import dayjs from 'dayjs';
import type { ReactElement } from 'react';

export interface RefreshStatusTagProps {
  status?: string;
  lastRefreshTime?: string | null;
  error?: string | null;
}

export const RefreshStatusTag = ({
  status,
  lastRefreshTime,
  error
}: RefreshStatusTagProps): ReactElement => {
  const t = useTranslation();
  if (status === 'pending' || status === 'running') {
    return (
      <Tag color="processing" icon={<LoadingOutlined />}>
        {t('pages.account.user_group.refresh_status.computing')}
      </Tag>
    );
  }
  if (status === 'failed') {
    return (
      <span>
        <Tooltip title={error ?? undefined}>
          <Tag color="error">{t('pages.account.user_group.refresh_status.failed')}</Tag>
        </Tooltip>
        {error ? (
          <Typography.Text type="danger" style={{ fontSize: 12 }}>
            {error}
          </Typography.Text>
        ) : null}
      </span>
    );
  }
  if (status === 'success') {
    return (
      <span>
        {lastRefreshTime ? dayjs(lastRefreshTime).format('YYYY-MM-DD HH:mm:ss') : '-'}
      </span>
    );
  }
  return <span>-</span>;
};

export default RefreshStatusTag;
