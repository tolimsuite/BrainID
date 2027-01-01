import { history } from '@@/core/history';
import { ExclamationCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageTransition } from '@brainid/site-motion';
import { PageContainer } from '@brainid/site-ui';
import type { IdentitySourceConfigGetResult, IdentitySourceGetResult } from '@brainid/api-client';
import type { ProFormInstance } from '@ant-design/pro-components';
import {
  FooterToolbar,
  ProCard,
  ProDescriptions,
  StepsForm
} from '@ant-design/pro-components';
import type { ProDescriptionsColumn } from '@ant-design/pro-components';
import { App, Button, Skeleton, Spin } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';
import dayjs from 'dayjs';

import BasicConfig from './components/basic-config';
import type { BasicConfigInstance } from './components/basic-config';
import EventRecord from './components/event-record';
import JobConfig from './components/job-config';
import StrategyConfig from './components/strategy-config';
import SyncHistory from './components/sync-history';
import { ConfigFormLayout, IdentitySourceDetailTabs, JobMode } from './constant';
import {
  getIdentitySource,
  getIdentitySourceConfig,
  identitySourceConfigValidator,
  saveIdentitySourceConfig,
  updateIdentitySource
} from './service';
import { deleteIdentitySource } from '../identity-source-list/service';
import useStyles from './style';
import { useAdministratorPermission } from '@/components/administrator-permission';
import { getPageQuery } from '@/utils';
import {
  IDENTITY_SOURCE_SECRET_FIELDS,
  clearLoadedSecrets,
  omitUnchangedSecrets
} from '@/utils/secret';

function buildDetailSearch(type: string, id: string): string {
  const params = new URLSearchParams({ type, id });
  return `?${params.toString()}`;
}

export const IdentitySourceDetail = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:identity_source:manage');
  const [id, setId] = useState('');
  const [tabActiveKey, setTabActiveKey] = useState<string>();
  const [detailLoading, setDetailLoading] = useState(false);
  const [configLoading, setConfigLoading] = useState(false);
  const [detail, setDetail] = useState<IdentitySourceGetResult>();
  const [configured, setConfigured] = useState<boolean>(false);
  const baseFormRef = useRef<ProFormInstance | undefined>(undefined);
  const basicConfigRef = useRef<BasicConfigInstance | undefined>(undefined);
  const jobFormRef = useRef<ProFormInstance | undefined>(undefined);
  const strategyFormRef = useRef<ProFormInstance | undefined>(undefined);
  const [current, setCurrent] = useState(0);

  const goIdentitySourceList = (): void => {
    history.push('/account/identity-source');
  };

  useEffect(() => {
    const query = getPageQuery();
    const sourceId = query.id ?? '';
    const type = query.type;
    if (!sourceId) {
      void message.warning(t('pages.account.identity_source_detail.warning.message'));
      goIdentitySourceList();
      return;
    }
    setId(sourceId);
    const validTabs: string[] = Object.values(IdentitySourceDetailTabs);
    if (!type || !validTabs.includes(type)) {
      setTabActiveKey(IdentitySourceDetailTabs.config);
      window.history.replaceState(
        null,
        '',
        buildDetailSearch(IdentitySourceDetailTabs.config, sourceId)
      );
      return;
    }
    setTabActiveKey(type);

  }, []);

  useEffect(() => {
    if (!id) {
      return;
    }
    let active = true;
    setDetailLoading(true);
    void getIdentitySource(id)
      .then((result) => {
        if (active && result) {
          setDetail(result);
        }
      })
      .finally(() => {
        if (active) {
          setDetailLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [id]);

  useEffect(() => {
    if (tabActiveKey !== IdentitySourceDetailTabs.config || !id) {
      return;
    }
    let active = true;
    setConfigLoading(true);
    void getIdentitySourceConfig(id)
      .then((result) => {
        if (!active || !result) {
          return;
        }
        setConfigured(result.configured ?? false);
        const strategyConfig = (result.strategyConfig ?? {}) as {
          organization?: { targetId?: string };
          user?: Record<string, unknown>;
        };
        const organization = strategyConfig.organization ?? {};
        baseFormRef.current?.setFieldsValue({
          basicConfig: clearLoadedSecrets(
            { ...(result.basicConfig ?? {}) } as Record<string, unknown>,
            IDENTITY_SOURCE_SECRET_FIELDS
          )
        });
        strategyFormRef.current?.setFieldsValue({
          strategyConfig: {
            ...strategyConfig,
            organization: {
              targetId: organization.targetId
                ? { value: organization.targetId, label: undefined }
                : undefined
            }
          }
        });
        const jobConfig = (result.jobConfig ?? {}) as {
          mode?: string;
          value?: string;
          dayOfWeek?: string[];
        };
        jobFormRef.current?.setFieldsValue({
          jobConfig: {
            ...jobConfig,
            interval:
              jobConfig.mode === JobMode.period && jobConfig.value
                ? Number(jobConfig.value)
                : undefined,
            time:
              jobConfig.mode === JobMode.timed && jobConfig.value
                ? dayjs(jobConfig.value, 'HH:mm:ss')
                : undefined
          }
        });
      })
      .catch(() => undefined)
      .finally(() => {
        if (active) {
          setConfigLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [tabActiveKey, id]);

  const onSave = async (
    _key: React.Key | React.Key[],
    record: IdentitySourceGetResult
  ): Promise<boolean> => {
    try {
      const { success } = await updateIdentitySource({
        id: record.id ?? id,
        name: record.name as string,
        remark: record.remark
      });
      if (success) {
        message.success(t('app.operation_success'));
        setDetail(record);
        return true;
      }
    } catch {
      message.error(t('app.operation_failed'));
    }
    return false;
  };

  const descriptionColumns: ProDescriptionsColumn<IdentitySourceGetResult>[] = [
    {
      key: 'name',
      title: t('pages.account.identity_source_detail.name'),
      dataIndex: 'name'
    },
    {
      key: 'remark',
      title: t('pages.account.identity_source_detail.remark'),
      dataIndex: 'remark',
      valueType: 'textarea',
      fieldProps: { rows: 2, maxLength: 20 }
    },
    {
      key: 'code',
      title: t('pages.account.identity_source_detail.code'),
      dataIndex: 'code',
      editable: false,
      copyable: true
    },
    {
      key: 'createTime',
      title: t('pages.account.identity_source_detail.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      editable: false
    }
  ];

  const content = detailLoading ? (
    <Skeleton active paragraph={{ rows: 1 }} />
  ) : (
    <ProDescriptions<IdentitySourceGetResult>
      size="small"
      column={2}
      dataSource={detail}
      editable={canManage ? { onSave } : undefined}
      columns={descriptionColumns}
    />
  );

  return (
    <PageContainer
      onBack={() => {
        goIdentitySourceList();
      }}
      title={
        detailLoading ? (
          <Skeleton.Input style={{ width: 50 }} active size="small" />
        ) : (
          detail?.name
        )
      }
      content={<>{content}</>}
      tabList={[
        {
          key: IdentitySourceDetailTabs.config,
          tab: t('pages.account.identity_source_detail.page_container.tab_list.config')
        },
        {
          key: IdentitySourceDetailTabs.sync_history,
          tab: t(
            'pages.account.identity_source_detail.page_container.tab_list.sync_history'
          )
        },
        {
          key: IdentitySourceDetailTabs.event_record,
          tab: t(
            'pages.account.identity_source_detail.page_container.tab_list.event_record'
          )
        }
      ]}
      extra={
        canManage
          ? [
              <Button
                key="delete"
                type="primary"
                danger
                onClick={() => {
                  const confirmed = modal.error({
                    centered: true,
                    title: t('pages.account.identity_source_detail.extra.delete_confirm_title'),
                    icon: <ExclamationCircleFilled />,
                    content: t('pages.account.identity_source_detail.extra.delete_confirm_content'),
                    okText: t('app.confirm'),
                    okType: 'danger',
                    okCancel: true,
                    cancelText: t('app.cancel'),
                    onOk: async () => {
                      try {
                        const { success } = await deleteIdentitySource(id);
                        if (success) {
                          message.success(t('app.operation_success'));
                          confirmed.destroy();
                          goIdentitySourceList();
                        }
                      } catch {
                        message.error(t('app.operation_failed'));
                      }
                    }
                  });
                }}
              >
                {t('pages.account.identity_source_detail.extra.delete')}
              </Button>
            ]
          : []
      }
      tabActiveKey={tabActiveKey}
      onTabChange={(key: string) => {
        setTabActiveKey(key);
        window.history.replaceState(null, '', buildDetailSearch(key, id));
      }}
    >
      <PageTransition transitionKey={tabActiveKey ?? 'loading'}>
        {IdentitySourceDetailTabs.config === tabActiveKey && (
          <ProCard>
            <Spin spinning={detailLoading || configLoading}>
              <StepsForm
                containerStyle={{ width: '100%' }}
                current={current}
                onCurrentChange={setCurrent}
                formProps={{
                  layout: 'horizontal',
                  ...ConfigFormLayout,
                  readonly: !canManage
                }}
                onFinish={async (config) => {
                  if (!canManage) {
                    return;
                  }
                  try {
                    setDetailLoading(true);
                    const strategyConfig = (config.strategyConfig ?? {}) as {
                      organization?: { targetId?: { value?: string } | string };
                      user?: Record<string, unknown>;
                    };
                    const organization = strategyConfig.organization ?? {};
                    const targetId =
                      typeof organization.targetId === 'object'
                        ? organization.targetId?.value
                        : organization.targetId;
                    const jobConfigRaw = (config.jobConfig ?? {}) as {
                      dayOfWeek?: string[];
                      mode?: JobMode;
                      interval?: number;
                      time?: dayjs.Dayjs;
                    };
                    const { success } = await saveIdentitySourceConfig({
                      id,
                      basicConfig: omitUnchangedSecrets(
                        (config.basicConfig ?? {}) as Record<string, unknown>,
                        IDENTITY_SOURCE_SECRET_FIELDS
                      ) as IdentitySourceConfigGetResult['basicConfig'],
                      strategyConfig: {
                        organization: { targetId },
                        user: strategyConfig.user ?? {}
                      } as never,
                      jobConfig: {
                        dayOfWeek: jobConfigRaw.dayOfWeek ?? [],
                        mode: jobConfigRaw.mode,
                        value:
                          jobConfigRaw.mode === JobMode.period
                            ? String(jobConfigRaw.interval ?? '')
                            : jobConfigRaw.time
                              ? jobConfigRaw.time.format('HH:mm:ss')
                              : ''
                      } as never
                    });
                    if (success) {
                      setCurrent(0);
                      message.success(t('app.operation_success'));
                      const refreshed = await getIdentitySource(id);
                      if (refreshed) {
                        setDetail(refreshed);
                      }
                    }
                  } catch {
                    message.error(t('app.operation_failed'));
                  } finally {
                    setDetailLoading(false);
                  }
                }}
                submitter={
                  canManage
                    ? {
                        render: (_, dom) => (
                          <FooterToolbar>{dom.map((item) => item)}</FooterToolbar>
                        )
                      }
                    : false
                }
              >
                <StepsForm.StepForm
                  scrollToFirstError
                  name="base-config"
                  title={t('pages.account.identity_source_detail.step_form.base_config')}
                  formRef={baseFormRef}
                  className={styles.step_form}
                  onFinish={async () => {
                    if (!canManage) {
                      return true;
                    }
                    const connect = await basicConfigRef.current?.configValidator();
                    return Promise.resolve(connect ?? false);
                  }}
                >
                  <BasicConfig
                    provider={detail?.provider}
                    configured={configured}
                    canManage={canManage}
                    formRef={baseFormRef}
                    basicConfigRef={basicConfigRef}
                    onConfigValidator={async (config) => {
                      setConfigLoading(true);
                      try {
                        const { result } = await identitySourceConfigValidator({
                          provider: (detail?.provider ?? 'dingtalk') as 'dingtalk' | 'feishu',
                          config
                        });
                        return result ?? false;
                      } finally {
                        setConfigLoading(false);
                      }
                    }}
                  />
                </StepsForm.StepForm>
                <StepsForm.StepForm
                  scrollToFirstError
                  name="strategy-config"
                  title={t('pages.account.identity_source_detail.step_form.strategy_config')}
                  formRef={strategyFormRef}
                >
                  {configured !== undefined && <StrategyConfig configured={configured} />}
                </StepsForm.StepForm>
                <StepsForm.StepForm
                  scrollToFirstError
                  name="job-config"
                  title={t('pages.account.identity_source_detail.step_form.job_config')}
                  formRef={jobFormRef}
                >
                  {configured !== undefined && <JobConfig configured={configured} />}
                </StepsForm.StepForm>
              </StepsForm>
            </Spin>
          </ProCard>
        )}
        {IdentitySourceDetailTabs.sync_history === tabActiveKey && (
          <SyncHistory identitySourceId={id} />
        )}
        {IdentitySourceDetailTabs.event_record === tabActiveKey && (
          <EventRecord identitySourceId={id} />
        )}
      </PageTransition>
    </PageContainer>
  );
};

export default IdentitySourceDetail;
