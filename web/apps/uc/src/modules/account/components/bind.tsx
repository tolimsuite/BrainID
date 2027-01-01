import type { BoundIdpListResult } from '@brainid/api-client';
import { Reveal } from '@brainid/site-motion';
import { ICON_LIST } from '@brainid/site-ui';
import { isTrustedPopupMessage, resolvePopupOrigin } from '@brainid/site-utils';
import { useTranslation } from '@brainid/site-i18n/react';
import { Avatar, Button, List, Modal, Skeleton, message } from 'antd';
import { createStyles } from 'antd-style';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

import { getPageQuery, openPopup } from '../../../utils';
import { fetchBoundIdpList, unbindIdp } from '../requests';

const useStyles = createStyles(({ prefixCls }) => {
  const antCls = `.${prefixCls}`;
  return {
    list: {
      [`${antCls}-list-item-meta-title`]: {
        marginTop: 0
      },
      [`${antCls}-icon`]: {
        fontSize: 30,
        height: '100%'
      }
    }
  };
});

export const BindingView = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const [loading, setLoading] = useState(true);
  const [boundIdpList, setBoundIdpList] = useState<BoundIdpListResult[]>([]);

  const loadList = async (): Promise<void> => {
    setLoading(true);
    try {
      setBoundIdpList(await fetchBoundIdpList());
    } catch {
      setBoundIdpList([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadList();
  }, []);

  const confirmUnbind = (idp: BoundIdpListResult): void => {
    Modal.warning({
      closable: false,
      maskClosable: false,
      title: t('app.notice'),
      content: t('page.account.unbind_confirm_content'),
      okText: t('app.confirm'),
      okType: 'primary',
      centered: true,
      okCancel: true,
      cancelText: t('app.cancel'),
      onOk: async () => {
        if (!idp.id) {
          return;
        }
        try {
          const result = await unbindIdp(idp.id);
          if (result.success) {
            message.success(t('page.account.unbind.success'));
            await loadList();
            return;
          }
          message.error(result.message ?? t('app.operation_failed'));
        } catch {
          message.error(t('app.operation_failed'));
        }
      }
    });
  };

  const openBind = (idp: BoundIdpListResult): void => {
    if (!idp.authorizationUri) {
      return;
    }
    const { redirect_uri } = getPageQuery();
    let path = idp.authorizationUri;
    if (redirect_uri) {
      path = `${path}?redirect_uri=${encodeURIComponent(redirect_uri)}`;
    }
    const expectedOrigin = resolvePopupOrigin(path);
    openPopup(path, (event, popup) => {
      if (!isTrustedPopupMessage(event, popup, expectedOrigin) || typeof event.data !== 'string') {
        return;
      }
      let payload: { success?: boolean; message?: string };
      try {
        payload = JSON.parse(event.data) as { success?: boolean; message?: string };
      } catch {
        return;
      }
      if (payload.success) {
        message.success(t('app.operation_success'));
        void loadList();
        return;
      }
      if (payload.message) {
        message.error(payload.message);
      }
    });
  };

  const getData = () =>
    boundIdpList.map((idp) => ({
      title: idp.name,
      description: idp.bound
        ? t('page.account.bind.confirmed', { name: idp.name })
        : t('page.account.bind.unconfirmed', { name: idp.name }),
      actions: [
        idp.bound ? (
          <Button type="link" danger key="unbind" onClick={() => confirmUnbind(idp)}>
            {t('page.account.unbind')}
          </Button>
        ) : (
          <Button type="link" key="bind" onClick={() => openBind(idp)}>
            {t('page.account.bind')}
          </Button>
        )
      ],
      avatar: (
        <Avatar
          shape="square"
          size={50}
          src={idp.type ? ICON_LIST[idp.type] : undefined}
          key={idp.code}
        />
      )
    }));

  return (
    <Skeleton loading={loading} active paragraph={{ rows: 5 }}>
      <Reveal>
        <List
          className={styles.list}
          itemLayout="horizontal"
          dataSource={getData()}
          renderItem={(item) => (
            <List.Item actions={item.actions}>
              <List.Item.Meta
                avatar={item.avatar}
                title={item.title}
                description={item.description}
              />
            </List.Item>
          )}
        />
      </Reveal>
    </Skeleton>
  );
};

export default BindingView;
