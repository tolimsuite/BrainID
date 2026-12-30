import { ExportOutlined, PlusOutlined } from '@ant-design/icons';
import { useLocale, useTranslation } from '@brainid/site-i18n/react';
import { Avatar, Button, Popconfirm, Tag, Tooltip } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

import {
  appDisplayName,
  appInitial,
  formatReviewedTime,
  resolveAccessStatus,
  resolveAuthorizationType,
  statusTagColor
} from '../model';
import type { UcAppListItem } from '../model';

const useStyles = createStyles(({ token, css }) => ({
  card: css({
    display: 'flex',
    flex: 1,
    flexDirection: 'column',
    gap: 16,
    height: '100%',
    padding: 24,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    transition: `border-color ${token.motionDurationMid} ease, box-shadow ${token.motionDurationMid} ease`,
    '&:hover': {
      borderColor: 'var(--brainid-border-strong)',
      boxShadow: 'var(--brainid-shadow-md)'
    },
    '@media (max-width: 767px)': {
      padding: 20
    }
  }),
  cardTop: css({
    display: 'flex',
    alignItems: 'flex-start',
    gap: 12
  }),
  avatar: css({
    flex: 'none',
    backgroundColor: 'var(--brainid-accent-soft)',
    color: 'var(--brainid-accent-text)',
    fontSize: 20,
    fontWeight: 600
  }),
  titleBlock: css({
    minWidth: 0,
    flex: 1
  }),
  cardTitle: css({
    margin: 0,
    overflow: 'hidden',
    color: 'var(--brainid-text)',
    fontSize: 16,
    fontWeight: 600,
    lineHeight: 1.4,
    textOverflow: 'ellipsis',
    whiteSpace: 'nowrap'
  }),
  tags: css({
    display: 'flex',
    flexWrap: 'wrap',
    gap: 4,
    marginTop: 6
  }),
  description: css({
    display: '-webkit-box',
    flex: 1,
    margin: 0,
    overflow: 'hidden',
    color: 'var(--brainid-text-secondary)',
    fontSize: 13,
    lineHeight: 1.65,
    WebkitBoxOrient: 'vertical',
    WebkitLineClamp: 3
  }),
  loginCount: css({
    color: 'var(--brainid-text-tertiary)',
    fontSize: 12,
    lineHeight: 1.5
  }),
  note: css({
    display: 'flex',
    flexDirection: 'column',
    gap: 4,
    padding: 12,
    borderRadius: 'var(--brainid-radius-sm)',
    backgroundColor: 'var(--brainid-surface-subtle)',
    color: 'var(--brainid-text-secondary)',
    fontSize: 12,
    lineHeight: 1.6,
    overflowWrap: 'anywhere'
  }),
  actions: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'flex-end',
    gap: 8,
    marginTop: 'auto',
    paddingTop: 4
  })
}));

export interface AppCardProps {
  app: UcAppListItem;
  onApply: (app: UcAppListItem) => void;
  onCancel: (app: UcAppListItem) => Promise<void>;
}

export const AppCard = ({ app, onApply, onCancel }: AppCardProps): ReactElement => {
  const t = useTranslation();
  const locale = useLocale();
  const { styles } = useStyles();
  const status = resolveAccessStatus(app);
  const authorizationType = resolveAuthorizationType(app);
  const name = appDisplayName(app) || t('page.apps.unnamed');
  const launchUrl = app.initLoginUrl?.trim();
  const reviewedTime = formatReviewedTime(app.reviewedTime, locale);

  const renderAction = (): ReactElement => {
    if (status === 'authorized') {
      const button = (
        <Button
          type="primary"
          icon={<ExportOutlined aria-hidden="true" />}
          disabled={!launchUrl}
          onClick={() => {
            if (launchUrl) {
              window.open(launchUrl, '_blank', 'noopener,noreferrer');
            }
          }}
        >
          {t('page.apps.action.open')}
        </Button>
      );
      if (launchUrl) {
        return button;
      }
      return (
        <Tooltip title={t('page.apps.action.open_disabled')}>
          <span>{button}</span>
        </Tooltip>
      );
    }
    if (status === 'pending') {
      const cancelButton = (
        <Button danger disabled={!app.requestId}>
          {t('page.apps.action.cancel')}
        </Button>
      );
      if (!app.requestId) {
        return cancelButton;
      }
      return (
        <Popconfirm
          title={t('page.apps.action.cancel_confirm')}
          okText={t('page.apps.action.cancel_confirm_ok')}
          cancelText={t('page.apps.action.cancel_confirm_cancel')}
          okButtonProps={{ danger: true }}
          onConfirm={() => onCancel(app)}
        >
          {cancelButton}
        </Popconfirm>
      );
    }
    const isReapply = status === 'rejected';
    return (
      <Button
        type={isReapply ? 'default' : 'primary'}
        icon={<PlusOutlined aria-hidden="true" />}
        disabled={!app.id}
        onClick={() => onApply(app)}
      >
        {t(isReapply ? 'page.apps.action.reapply' : 'page.apps.action.apply')}
      </Button>
    );
  };

  return (
    <article className={styles.card}>
      <div className={styles.cardTop}>
        <Avatar
          shape="square"
          size={48}
          src={app.icon || undefined}
          className={styles.avatar}
          alt={name}
        >
          {appInitial(app)}
        </Avatar>
        <div className={styles.titleBlock}>
          <h3 className={styles.cardTitle} title={name}>
            {name}
          </h3>
          <div className={styles.tags}>
            {app.protocol ? <Tag>{app.protocol}</Tag> : null}
            {authorizationType ? (
              <Tag>{t(`page.apps.authorization_type.${authorizationType}`)}</Tag>
            ) : null}
            <Tag color={statusTagColor(status)}>{t(`page.apps.status.${status}`)}</Tag>
          </div>
        </div>
      </div>
      <p className={styles.description}>
        {app.description?.trim() || t('page.apps.no_description')}
      </p>
      <div className={styles.loginCount}>
        {t('page.apps.login_count', { count: app.loginCount ?? 0 })}
      </div>
      {status === 'pending' && app.requestReason ? (
        <div className={styles.note}>
          {t('page.apps.request.reason', { reason: app.requestReason })}
        </div>
      ) : null}
      {status === 'rejected' && (app.reviewRemark || reviewedTime) ? (
        <div className={styles.note}>
          {app.reviewRemark ? (
            <span>{t('page.apps.request.review_remark', { remark: app.reviewRemark })}</span>
          ) : null}
          {reviewedTime ? (
            <span>{t('page.apps.request.reviewed_time', { time: reviewedTime })}</span>
          ) : null}
        </div>
      ) : null}
      <div className={styles.actions}>{renderAction()}</div>
    </article>
  );
};

export default AppCard;
