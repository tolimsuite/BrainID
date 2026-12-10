import { useTranslation } from '@brainid/site-i18n/react';
import { getChildOrganization, getRootOrganization } from '../../../user-list/requests';
import { updateTreeData } from '@brainid/site-utils';
import type { TreeDataNode } from '@brainid/site-utils';
import { ProFormItem, ProFormSwitch, ProFormText } from '@ant-design/pro-components';
import { Divider, TreeSelect } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

export interface StrategyConfigProps {
  configured: boolean;
}

export const StrategyConfig = ({ configured }: StrategyConfigProps): ReactElement => {
  const t = useTranslation();
  const [organizationData, setOrganizationData] = useState<TreeDataNode[]>([]);

  useEffect(() => {
    let active = true;
    void getRootOrganization().then((root) => {
      if (active && root) {
        setOrganizationData([root as unknown as TreeDataNode]);
      }
    });
    return () => {
      active = false;
    };
  }, [configured]);

  const loadData = async (node: TreeDataNode): Promise<void> => {
    const children = await getChildOrganization(node.id);
    setOrganizationData((origin) =>
      updateTreeData(
        origin,
        node.id,
        children as unknown as TreeDataNode[]
      )
    );
    return Promise.resolve();
  };

  const targetExtra = (
    <span>
      {t('pages.account.identity_source_detail.strategy_config.target_extra.0')}
      <br />
      {t('pages.account.identity_source_detail.strategy_config.target_extra.1')}{' '}
    </span>
  );

  return (
    <>
      <Divider orientation="horizontal" titlePlacement="left" plain>
        {t('pages.account.identity_source_detail.strategy_config.organization_policies')}
      </Divider>
      <ProFormItem
        name={['strategyConfig', 'organization', 'targetId']}
        label={t(
          'pages.account.identity_source_detail.strategy_config.organization_policies.target_id'
        )}
        extra={targetExtra}
      >
        <TreeSelect
          placeholder={t(
            'pages.account.identity_source_detail.strategy_config.organization_policies.target_id.placeholder'
          )}
          allowClear
          labelInValue
          loadData={(node) => loadData(node as unknown as TreeDataNode)}
          treeData={organizationData}
          treeNodeFilterProp="name"
          fieldNames={{ label: 'name', value: 'id' }}
        />
      </ProFormItem>
      <Divider orientation="horizontal" titlePlacement="left" plain>
        {t('pages.account.identity_source_detail.strategy_config.user_policies')}
      </Divider>
      <ProFormText.Password
        name={['strategyConfig', 'user', 'defaultPassword']}
        label={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.default_password'
        )}
        extra={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.default_password.extra'
        )}
        placeholder={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.default_password.placeholder'
        )}
        fieldProps={{ autoComplete: 'new-password' }}
      />
      <ProFormSwitch
        name={['strategyConfig', 'user', 'enabled']}
        label={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.enabled'
        )}
        initialValue
        extra={
          <>
            <span>
              {t(
                'pages.account.identity_source_detail.strategy_config.user_policies.enabled.extra.0'
              )}
            </span>
            <br />
            <span style={{ color: 'red' }}>
              {t(
                'pages.account.identity_source_detail.strategy_config.user_policies.enabled.extra.1'
              )}
            </span>
          </>
        }
      />
      <ProFormSwitch
        name={['strategyConfig', 'user', 'emailNotify']}
        label={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.email_notify'
        )}
        initialValue
        extra={t(
          'pages.account.identity_source_detail.strategy_config.user_policies.email_notify.extra'
        )}
      />
    </>
  );
};

export default StrategyConfig;
