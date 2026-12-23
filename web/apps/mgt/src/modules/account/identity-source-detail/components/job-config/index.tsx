import { useTranslation } from '@brainid/site-i18n/react';
import {
  ProCard,
  ProFormCheckbox,
  ProFormDependency,
  ProFormDigit,
  ProFormRadio,
  ProFormTimePicker
} from '@ant-design/pro-components';
import { Alert, Divider } from 'antd';
import type { ReactElement } from 'react';

import { JobMode } from '../../constant';

export interface JobConfigProps {
  configured: boolean;
}

export const JobConfig = ({ configured }: JobConfigProps): ReactElement => {
  const t = useTranslation();
  void configured;
  return (
    <>
      <Alert
        type="info"
        banner
        showIcon
        description={t('pages.account.identity_source_detail.job_config.alert.description')}
      />
      <br />
      <ProCard headerBordered>
        <ProFormCheckbox.Group
          name={['jobConfig', 'dayOfWeek']}
          options={[
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.0'),
              value: 'always'
            }
          ]}
        />
        <Divider />
        <ProFormCheckbox.Group
          name={['jobConfig', 'dayOfWeek']}
          rules={[
            {
              required: true,
              message: t(
                'pages.account.identity_source_detail.job_config.day_of_week.rule.0.message'
              )
            }
          ]}
          options={[
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.1'),
              value: 'monday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.2'),
              value: 'tuesday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.3'),
              value: 'wednesday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.4'),
              value: 'thursday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.5'),
              value: 'friday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.6'),
              value: 'saturday'
            },
            {
              label: t('pages.account.identity_source_detail.job_config.day_of_week.options.7'),
              value: 'sunday'
            }
          ]}
        />
        <Divider />
        <ProFormRadio.Group
          name={['jobConfig', 'mode']}
          options={[
            {
              label: t('pages.account.identity_source_detail.job_config.mode.options.0'),
              value: JobMode.period
            },
            {
              label: t('pages.account.identity_source_detail.job_config.mode.options.1'),
              value: JobMode.timed
            }
          ]}
          rules={[
            {
              required: true,
              message: t('pages.account.identity_source_detail.job_config.mode.rule.0.message')
            }
          ]}
        />
        <ProFormDependency name={['jobConfig', 'mode']}>
          {({ jobConfig }) => {
            if (jobConfig?.mode === JobMode.period) {
              return (
                <ProFormDigit
                  min={1}
                  max={24}
                  name={['jobConfig', 'interval']}
                  width="xs"
                  addonBefore={t(
                    'pages.account.identity_source_detail.job_config.interval.addon_before'
                  )}
                  addonWarpStyle={{ flexWrap: 'nowrap' }}
                  addonAfter={t(
                    'pages.account.identity_source_detail.job_config.interval.addon_after'
                  )}
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.account.identity_source_detail.job_config.interval.rule.0.message'
                      )
                    }
                  ]}
                />
              );
            }
            if (jobConfig?.mode === JobMode.timed) {
              return (
                <ProFormTimePicker
                  addonBefore={t(
                    'pages.account.identity_source_detail.job_config.time.addon_before'
                  )}
                  width="xs"
                  name={['jobConfig', 'time']}
                  rules={[
                    {
                      required: true,
                      message: t(
                        'pages.account.identity_source_detail.job_config.time.addon_before.rule.0.message'
                      )
                    }
                  ]}
                />
              );
            }
            return <></>;
          }}
        </ProFormDependency>
      </ProCard>
    </>
  );
};

export default JobConfig;
