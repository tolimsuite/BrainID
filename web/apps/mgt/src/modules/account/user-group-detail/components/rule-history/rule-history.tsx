import { useTranslation } from '@brainid/site-i18n/react';
import type { UserGroupRuleHistoryResult } from '@brainid/api-client';
import { Alert, Button, Card, Modal, Table } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { RuleSummary, readApiErrorMessage, toRule } from '../../../user-group-rule';
import { getUserGroupRuleHistory } from '../../../user-list/requests';

export interface RuleHistoryProps {
  id: string;
}

const PAGE_SIZE = 10;

export const RuleHistory = ({ id }: RuleHistoryProps): ReactElement => {
  const t = useTranslation();
  const [list, setList] = useState<UserGroupRuleHistoryResult[]>([]);
  const [total, setTotal] = useState(0);
  const [current, setCurrent] = useState(1);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();
  const [viewing, setViewing] = useState<UserGroupRuleHistoryResult>();

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(undefined);
    void getUserGroupRuleHistory(id, { current, pageSize: PAGE_SIZE })
      .then((result) => {
        if (!active) {
          return;
        }
        setList(result.list ?? []);
        setTotal(result.pagination?.total ?? 0);
      })
      .catch((reason) => {
        if (active) {
          setError(
            readApiErrorMessage(reason) ??
              t('pages.account.user_group_detail.rule.history_load_failed')
          );
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [id, current]);

  return (
    <Card size="small" title={t('pages.account.user_group_detail.rule.history_title')}>
      {error && <Alert type="error" showIcon title={error} />}
      <Table<UserGroupRuleHistoryResult>
        size="small"
        rowKey="id"
        loading={loading}
        dataSource={list}
        locale={{ emptyText: t('pages.account.user_group_detail.rule.history_empty') }}
        pagination={{
          current,
          pageSize: PAGE_SIZE,
          total,
          showSizeChanger: false,
          onChange: (page) => setCurrent(page)
        }}
        columns={[
          {
            title: t('pages.account.user_group_detail.rule.history_version'),
            dataIndex: 'version',
            width: 70,
            render: (version: number) => `v${version}`
          },
          {
            title: t('pages.account.user_group_detail.rule.history_create_time'),
            dataIndex: 'createTime',
            width: 170
          },
          {
            title: t('pages.account.user_group_detail.rule.history_create_by'),
            dataIndex: 'createBy',
            width: 130
          },
          {
            title: t('pages.account.user_group_detail.rule.history_rule'),
            render: (_, record) => <RuleSummary rule={toRule(record.filterRule)} />
          },
          {
            title: '',
            width: 100,
            render: (_, record) => (
              <Button type="link" size="small" onClick={() => setViewing(record)}>
                {t('pages.account.user_group_detail.rule.history_view_json')}
              </Button>
            )
          }
        ]}
      />
      <Modal
        open={viewing !== undefined}
        title={`${t('pages.account.user_group_detail.rule.history_json_title')} v${viewing?.version ?? ''}`}
        footer={null}
        onCancel={() => setViewing(undefined)}
        width={720}
      >
        <pre style={{ maxHeight: 400, overflow: 'auto', margin: 0 }}>
          {JSON.stringify(viewing?.filterRule ?? {}, null, 2)}
        </pre>
      </Modal>
    </Card>
  );
};

export default RuleHistory;
