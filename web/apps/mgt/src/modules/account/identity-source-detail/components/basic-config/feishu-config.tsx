import { useTranslation } from '@brainid/site-i18n/react';
import type { ProFormInstance } from '@ant-design/pro-components';
import { ProFormText } from '@ant-design/pro-components';
import { App, Button } from 'antd';
import type { RefObject } from 'react';
import { useCallback, useImperativeHandle } from 'react';
import type React from 'react';

import { BASIC_CONFIG_FROM_PARAM } from '../../constant';
import { isUnchangedSecret } from '@/utils/secret';
import type { BasicConfigInstance } from './index';
import { IdentitySourceProvider } from '../../../identity-source-list/constant';

export interface FeiShuConfigProps {
  configured: boolean;
  canManage?: boolean;
  onConfigValidator: (config: Record<string, string>) => Promise<boolean>;
  basicConfigRef: RefObject<BasicConfigInstance | undefined>;
  formRef?: React.RefObject<ProFormInstance | undefined>;
}

export const FeiShuConfig = ({
  configured = false,
  canManage = false,
  formRef,
  basicConfigRef,
  onConfigValidator
}: FeiShuConfigProps): React.ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();

  const configValidator = useCallback(async (): Promise<boolean> => {
    const current = formRef?.current;
    try {
      if (
        configured &&
        isUnchangedSecret(current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appSecret))
      ) {
        return true;
      }
      await current?.validateFields([
        BASIC_CONFIG_FROM_PARAM.appId,
        BASIC_CONFIG_FROM_PARAM.appSecret
      ]);
      const result = await onConfigValidator({
        provider: IdentitySourceProvider.feishu,
        appId: current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appId),
        appSecret: current?.getFieldValue(BASIC_CONFIG_FROM_PARAM.appSecret)
      });
      if (!result) {
        const error = t('pages.account.identity_source_detail.common.test_fail');
        current?.setFields([
          { name: BASIC_CONFIG_FROM_PARAM.appId, errors: [error] },
          { name: BASIC_CONFIG_FROM_PARAM.appSecret, errors: [error] }
        ]);
        return false;
      }
      message.success(t('pages.account.identity_source_detail.common.test_succeed'));
      return true;
    } catch {
      return false;
    }
  }, [formRef, onConfigValidator, message, t]);

  useImperativeHandle(
    basicConfigRef,
    () => {
      return { configValidator };
    },
    [configValidator]
  );

  return (
    <>
      <ProFormText
        name={BASIC_CONFIG_FROM_PARAM.appId}
        label={t('pages.account.identity_source_detail.basic_config.fei_shu.app_id')}
        placeholder={t(
          'pages.account.identity_source_detail.basic_config.fei_shu.app_id.placeholder'
        )}
        extra={t('pages.account.identity_source_detail.basic_config.fei_shu.app_id.extra')}
        rules={[
          {
            required: true,
            message: t(
              'pages.account.identity_source_detail.basic_config.fei_shu.app_id.rule.0.message'
            )
          }
        ]}
      />
      <ProFormText.Password
        name={BASIC_CONFIG_FROM_PARAM.appSecret}
        label={t('pages.account.identity_source_detail.common.app_secret')}
        placeholder={
          configured
            ? t('common.secret.stored_placeholder')
            : t('pages.account.identity_source_detail.common.app_secret.placeholder')
        }
        extra={t('pages.account.identity_source_detail.basic_config.fei_shu.app_secret.extra')}
        fieldProps={{ autoComplete: 'new-password' }}
        rules={
          configured
            ? []
            : [
                {
                  required: true,
                  message: t(
                    'pages.account.identity_source_detail.common.app_secret.rule.0.message'
                  )
                }
              ]
        }
        addonWarpStyle={{ flexWrap: 'nowrap' }}
        addonAfter={
          canManage ? (
            <Button type="default" onClick={configValidator}>
              {t('pages.account.identity_source_detail.common.test_connect')}
            </Button>
          ) : undefined
        }
      />
      <ProFormText.Password
        name={['basicConfig', 'encryptKey']}
        label={t('pages.account.identity_source_detail.basic_config.fei_shu.encrypt_key')}
        extra={t('pages.account.identity_source_detail.basic_config.fei_shu.encrypt_key.extra')}
        fieldProps={{ autoComplete: 'new-password' }}
      />
      <ProFormText.Password
        name={['basicConfig', 'verificationToken']}
        label={t('pages.account.identity_source_detail.basic_config.fei_shu.verification_token')}
        extra={t(
          'pages.account.identity_source_detail.basic_config.fei_shu.verification_token.extra'
        )}
        fieldProps={{ autoComplete: 'new-password' }}
      />
    </>
  );
};

export default FeiShuConfig;
