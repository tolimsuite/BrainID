import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard, ProList } from '@ant-design/pro-components';
import { Space, Spin, Tag } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import type { EmailTemplateList } from '../../data';
import { useAdministratorPermission } from '@/components/administrator-permission';

import { getMailTemplateList } from '../../service';
import MailTemplateBrowse from './mail-template-browse';
import MailTemplateConfig from './mail-template-config';
import useStyles from './style';

const prefixCls = 'setting-mail-template';

export interface MailTemplateProps {
  visible: boolean;
}

export const MailTemplate = ({ visible }: MailTemplateProps): ReactElement => {
  const t = useTranslation();
  const [configVisible, setConfigVisible] = useState(false);
  const [browseVisible, setBrowseVisible] = useState(false);
  const [title, setTitle] = useState<ReactNode>();
  const [content, setContent] = useState('');
  const [configCode, setConfigCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [dataSource, setDataSource] = useState<EmailTemplateList[]>([]);
  const { styles } = useStyles();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('setting:manage');

  const getList = async (): Promise<void> => {
    setLoading(true);
    try {
      const result = await getMailTemplateList();
      setDataSource(result);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (visible) {
      void getList();
    }

    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [visible]);

  const configOnClick = (configTitle: string, code: string): void => {
    setTitle(<span>{configTitle}</span>);
    setConfigVisible(true);
    setConfigCode(code);
  };

  const browseOnClick = (browseTitle: string, browseContent: string): void => {
    setTitle(<span>{browseTitle}</span>);
    setBrowseVisible(true);
    setContent(browseContent);
  };

  return (
    <div className={styles.main}>
      <ProCard className={prefixCls}>
        <Spin spinning={loading}>
          <ProList<EmailTemplateList>
            rowKey="code"
            split
            cardProps={{ styles: { body: { padding: 0 } } }}
            showActions="always"
            dataSource={dataSource}
            metas={{
              title: {
                render: (_dom, row) => [
                  <p
                    key={row.name}
                    onClick={() => {
                      if (canManage) {
                        configOnClick(row.name ?? '', row.code ?? '');
                      } else {
                        browseOnClick(row.name ?? '', row.content ?? '');
                      }
                    }}
                    className={`${prefixCls}-title`}
                  >
                    {row.name}
                  </p>
                ]
              },
              description: {},
              subTitle: {
                render: (_dom, row) => (
                  <Space size={0}>
                    {row.custom && (
                      <Tag key="customize" color="#108ee9">
                        {t('pages.setting.message.mail_template.sub_title')}
                      </Tag>
                    )}
                  </Space>
                )
              },
              actions: {
                render: (_dom, row) => [
                  ...(canManage
                    ? [
                        <a
                          key="config"
                          onClick={() => {
                            configOnClick(row.name ?? '', row.code ?? '');
                          }}
                          href="#"
                          onClickCapture={(event) => event.preventDefault()}
                        >
                          {t('pages.setting.message.mail_template_config')}
                        </a>
                      ]
                    : []),
                  <a
                    key="browse"
                    onClick={() => {
                      browseOnClick(row.name ?? '', row.content ?? '');
                    }}
                   href="#" onClickCapture={(event) => event.preventDefault()}>
                    {t('pages.setting.message.mail_template.actions.browse')}
                  </a>
                ]
              }
            }}
          />
          <MailTemplateConfig
            visible={configVisible}
            type={configCode}
            title={title}
            onClose={() => {
              setConfigVisible(false);
              void getList();
            }}
            onSubmit={() => {
              void getList();
            }}
          />
          <MailTemplateBrowse
            content={content}
            title={title}
            visible={browseVisible}
            onCancel={() => {
              setBrowseVisible(false);
            }}
          />
        </Spin>
      </ProCard>
    </div>
  );
};

export default MailTemplate;
