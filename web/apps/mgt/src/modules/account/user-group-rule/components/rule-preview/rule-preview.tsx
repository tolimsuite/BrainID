import { useTranslation } from '@brainid/site-i18n/react';
import type { UserGroupRulePreviewResult } from '@brainid/api-client';
import { Alert, Button, Space, Table, Typography } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { previewUserGroupRule } from '../../../user-list/requests';
import { readApiErrorMessage } from '../../error';
import type { RuleGroup } from '../../rule';

export interface RulePreviewProps {
  rule: RuleGroup;
}

export const RulePreview = ({ rule }: RulePreviewProps): ReactElement => {
  const t = useTranslation();
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<UserGroupRulePreviewResult>();
  const [error, setError] = useState<string>();
  const ruleKey = JSON.stringify(rule);

  useEffect(() => {
    setResult(undefined);
    setError(undefined);
  }, [ruleKey]);

  const handlePreview = async (): Promise<void> => {
    setLoading(true);
    setError(undefined);
    try {
      const response = await previewUserGroupRule(rule);
      if (response.success && response.result) {
        setResult(response.result);
      } else {
        setError(response.message ?? t('pages.account.user_group_rule.preview.failed'));
      }
    } catch (reason) {
      setError(readApiErrorMessage(reason) ?? t('pages.account.user_group_rule.preview.failed'));
    } finally {
      setLoading(false);
    }
  };

  const users = result?.users ?? [];

  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      <Button loading={loading} onClick={() => void handlePreview()}>
        {t('pages.account.user_group_rule.preview.button')}
      </Button>
      {error && <Alert type="error" title={error} showIcon />}
      {result && (
        <Space orientation="vertical" style={{ width: '100%' }}>
          <Typography.Text strong>{t('pages.account.user_group_rule.preview.title')}</Typography.Text>
          <Typography.Text>
            {t('pages.account.user_group_rule.preview.total', { total: result.total ?? 0 })}
          </Typography.Text>
          {users.length === 0 ? (
            <Typography.Text type="secondary">
              {t('pages.account.user_group_rule.preview.empty')}
            </Typography.Text>
          ) : (
            <Space orientation="vertical" style={{ width: '100%' }}>
              <Typography.Text type="secondary">
                {t('pages.account.user_group_rule.preview.sample')}
              </Typography.Text>
              <Table
                size="small"
                rowKey={(user) => user.id ?? ''}
                pagination={false}
                scroll={{ x: 720 }}
                dataSource={users}
                columns={[
                {
                  title: t('pages.account.user_group_rule.preview.column.name'),
                  dataIndex: 'fullName'
                },
                {
                  title: t('pages.account.user_group_rule.preview.column.username'),
                  dataIndex: 'username'
                },
                {
                  title: t('pages.account.user_group_rule.preview.column.email'),
                  dataIndex: 'email'
                },
                {
                  title: t('pages.account.user_group_rule.preview.column.phone'),
                  dataIndex: 'phone'
                },
                {
                  title: t('pages.account.user_group_rule.preview.column.organization'),
                  dataIndex: 'orgDisplayPath'
                }
                ]}
              />
            </Space>
          )}
        </Space>
      )}
    </Space>
  );
};

export default RulePreview;
