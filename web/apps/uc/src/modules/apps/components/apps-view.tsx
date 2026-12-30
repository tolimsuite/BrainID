import { useTranslation } from '@brainid/site-i18n/react';
import { Reveal, Stagger, StaggerItem } from '@brainid/site-motion';
import {
  App as AntdApp,
  Button,
  Empty,
  Input,
  Pagination,
  Result,
  Segmented,
  Select,
  Skeleton,
  message as staticMessage
} from 'antd';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { useAppCenter } from '../hooks/use-app-center';
import { APP_LOGIN_STATES } from '../model';
import type { AppLoginState, UcAppListItem } from '../model';
import { cancelAccessRequest, createAccessRequest } from '../requests';
import useStyles from '../style';
import { AccessRequestModal } from './access-request-modal';
import { AppCard } from './app-card';

const SKELETON_ITEMS = [0, 1, 2, 3, 4, 5];

export const AppsView = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { message: contextMessage } = AntdApp.useApp();
  const message =
    typeof contextMessage?.success === 'function' ? contextMessage : staticMessage;
  const {
    items,
    groups,
    total,
    page,
    pageSize,
    name,
    groupId,
    loginState,
    loading,
    failed,
    submitSearch,
    changeGroup,
    changeLoginState,
    changePage,
    refresh
  } = useAppCenter();
  const [requestTarget, setRequestTarget] = useState<UcAppListItem | null>(null);

  const handleCancel = async (app: UcAppListItem): Promise<void> => {
    if (!app.requestId) {
      message.error(t('page.apps.action.cancel_disabled'));
      return;
    }
    try {
      const result = await cancelAccessRequest(app.requestId);
      if (result.success) {
        message.success(t('page.apps.action.cancel_success'));
        refresh();
        return;
      }
      message.error(result.message ?? t('page.apps.action.cancel_failed'));
    } catch {
      message.error(t('page.apps.action.cancel_failed'));
    }
  };

  const handleSubmitRequest = async (app: UcAppListItem, reason: string): Promise<boolean> => {
    if (!app.id) {
      message.error(t('page.apps.request.failed'));
      return false;
    }
    try {
      const result = await createAccessRequest(app.id, reason);
      if (result.success) {
        message.success(t('page.apps.request.success'));
        setRequestTarget(null);
        refresh();
        return true;
      }
      message.error(result.message ?? t('page.apps.request.failed'));
    } catch {
      message.error(t('page.apps.request.failed'));
    }
    return false;
  };

  const renderContent = (): ReactElement => {
    if (loading) {
      return (
        <div className={styles.grid} aria-busy="true">
          {SKELETON_ITEMS.map((index) => (
            <div className={styles.skeletonCard} key={index}>
              <Skeleton
                active
                avatar={{ shape: 'square', size: 48 }}
                title
                paragraph={{ rows: 3 }}
              />
            </div>
          ))}
        </div>
      );
    }
    if (failed) {
      return (
        <div className={styles.statePanel}>
          <Result
            status="error"
            title={t('page.apps.load_failed')}
            extra={<Button onClick={refresh}>{t('page.apps.retry')}</Button>}
          />
        </div>
      );
    }
    if (items.length === 0) {
      return (
        <div className={styles.statePanel}>
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('page.apps.empty')} />
        </div>
      );
    }
    return (
      <>
        <Stagger
          className={styles.grid}
          key={`${name}:${groupId}:${loginState}:${page}`}
        >
          {items.map((app, index) => (
            <StaggerItem
              className={styles.gridItem}
              key={app.id ?? app.code ?? `${name}:${groupId}:${page}:${index}`}
            >
              <AppCard app={app} onApply={setRequestTarget} onCancel={handleCancel} />
            </StaggerItem>
          ))}
        </Stagger>
        <Pagination
          className={styles.pagination}
          current={page}
          pageSize={pageSize}
          total={total}
          showSizeChanger={false}
          hideOnSinglePage
          responsive
          onChange={changePage}
        />
      </>
    );
  };

  return (
    <div className={styles.view}>
      <Reveal className={styles.toolbar} delay={0.04}>
        <div
          className={styles.segmentedWrap}
          role="group"
          aria-label={t('page.apps.login_state.label')}
        >
          <Segmented<AppLoginState>
            className={styles.segmented}
            value={loginState}
            onChange={(value) => changeLoginState(value)}
            options={APP_LOGIN_STATES.map((state) => ({
              value: state,
              label: t(`page.apps.login_state.${state}`)
            }))}
          />
        </div>
        <Input.Search
          className={styles.search}
          allowClear
          enterButton={t('page.apps.search.button')}
          placeholder={t('page.apps.search.placeholder')}
          onSearch={submitSearch}
          onChange={(event) => {
            if (!event.target.value) {
              submitSearch('');
            }
          }}
        />
        <Select
          className={styles.groupSelect}
          aria-label={t('page.apps.group.label')}
          value={groupId}
          onChange={changeGroup}
          options={[
            { value: '', label: t('page.apps.group.all') },
            ...groups
              .filter((group): group is { id: string; name?: string } => Boolean(group.id))
              .map((group) => ({
                value: group.id,
                label: group.name?.trim() || group.id
              }))
          ]}
        />
      </Reveal>
      {renderContent()}
      {requestTarget ? (
        <AccessRequestModal
          key={`${requestTarget.id ?? 'app'}:${requestTarget.accessStatus ?? ''}`}
          app={requestTarget}
          onCancel={() => setRequestTarget(null)}
          onSubmit={(reason) => handleSubmitRequest(requestTarget, reason)}
        />
      ) : null}
    </div>
  );
};

export default AppsView;
