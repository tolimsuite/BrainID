import { AppstoreOutlined, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Avatar, Space, Tag, Typography } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import ReviewModal from './components/review-modal';
import type {
  AppAccessRequestReviewFormValues,
  AppAccessRequestRow,
  AppAccessRequestStatus,
  ReviewMode
} from './data';
import {
  approveAppAccessRequest,
  getAppAccessRequestList,
  rejectAppAccessRequest
} from './service';

const STATUS_TAG_COLOR: Record<AppAccessRequestStatus, string> = {
  PENDING: 'processing',
  APPROVED: 'success',
  REJECTED: 'error',
  CANCELLED: 'default'
};

interface ReviewState {
  mode: ReviewMode;
  record: AppAccessRequestRow;
}

export const AppAccessRequest = (): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const actionRef = useRef<ActionType>(undefined);
  const { hasPermission } = useAdministratorPermission();
  const canReview = hasPermission('app:access_request:manage');
  const [review, setReview] = useState<ReviewState>();

  const statusLabels: Record<AppAccessRequestStatus, string> = {
    PENDING: t('pages.app.access_request.status.pending'),
    APPROVED: t('pages.app.access_request.status.approved'),
    REJECTED: t('pages.app.access_request.status.rejected'),
    CANCELLED: t('pages.app.access_request.status.cancelled')
  };

  const renderEllipsisText = (text?: string): ReactElement | string => {
    if (!text) {
      return '-';
    }
    return (
      <Typography.Text
        ellipsis={{ tooltip: text }}
        style={{ display: 'block', maxWidth: '100%' }}
      >
        {text}
      </Typography.Text>
    );
  };

  const columns: ProColumns<AppAccessRequestRow>[] = [
    {
      title: t('pages.app.access_request.column.applicant'),
      dataIndex: 'username',
      width: 200,
      fieldProps: {
        placeholder: t('pages.app.access_request.search.username.placeholder')
      },
      render: (_, record) => {
        const displayName = record.fullName || record.username || '-';
        const showUsername =
          Boolean(record.username) && record.username !== displayName;
        return (
          <Space>
            <Avatar src={record.avatar || undefined} icon={<UserOutlined />} />
            <div>
              <div>{displayName}</div>
              {showUsername ? (
                <Typography.Text type="secondary">{record.username}</Typography.Text>
              ) : null}
            </div>
          </Space>
        );
      }
    },
    {
      title: t('pages.app.access_request.column.application'),
      dataIndex: 'appName',
      width: 240,
      fieldProps: {
        placeholder: t('pages.app.access_request.search.app_name.placeholder')
      },
      render: (_, record) => (
        <Space>
          <Avatar
            shape="square"
            src={record.appIcon || undefined}
            icon={<AppstoreOutlined />}
          />
          <div>
            <div>{record.appName || '-'}</div>
            <Space size={4} wrap>
              {record.appCode ? (
                <Typography.Text type="secondary">{record.appCode}</Typography.Text>
              ) : null}
              {record.appProtocol ? <Tag>{record.appProtocol}</Tag> : null}
            </Space>
          </div>
        </Space>
      )
    },
    {
      title: t('pages.app.access_request.column.status'),
      dataIndex: 'status',
      width: 120,
      valueType: 'select',
      valueEnum: {
        PENDING: { text: statusLabels.PENDING, status: 'Processing' },
        APPROVED: { text: statusLabels.APPROVED, status: 'Success' },
        REJECTED: { text: statusLabels.REJECTED, status: 'Error' },
        CANCELLED: { text: statusLabels.CANCELLED, status: 'Default' }
      },
      render: (_, record) => {
        if (!record.status) {
          return '-';
        }
        return (
          <Tag color={STATUS_TAG_COLOR[record.status]}>{statusLabels[record.status]}</Tag>
        );
      }
    },
    {
      title: t('pages.app.access_request.column.reason'),
      dataIndex: 'reason',
      width: 240,
      search: false,
      render: (_, record) => renderEllipsisText(record.reason)
    },
    {
      title: t('pages.app.access_request.column.review_remark'),
      dataIndex: 'reviewRemark',
      width: 240,
      search: false,
      render: (_, record) => renderEllipsisText(record.reviewRemark)
    },
    {
      title: t('pages.app.access_request.column.reviewer'),
      dataIndex: 'reviewerName',
      width: 140,
      search: false,
      render: (_, record) => record.reviewerName || '-'
    },
    {
      title: t('pages.app.access_request.column.create_time'),
      dataIndex: 'createTime',
      width: 180,
      valueType: 'dateTime',
      search: false
    },
    {
      title: t('pages.app.access_request.column.reviewed_time'),
      dataIndex: 'reviewedTime',
      width: 180,
      valueType: 'dateTime',
      search: false
    },
    {
      title: t('pages.app.access_request.column.actions'),
      key: 'option',
      valueType: 'option',
      width: 140,
      align: 'center',
      fixed: 'right',
      search: false,
      render: (_, record) => {
        if (record.status !== 'PENDING' || !canReview || !record.id) {
          return '-';
        }
        return (
          <Space size={8}>
            <Typography.Link
              onClick={() => {
                setReview({ mode: 'approve', record });
              }}
            >
              {t('pages.app.access_request.actions.approve')}
            </Typography.Link>
            <Typography.Link
              type="danger"
              onClick={() => {
                setReview({ mode: 'reject', record });
              }}
            >
              {t('pages.app.access_request.actions.reject')}
            </Typography.Link>
          </Space>
        );
      }
    }
  ];

  const handleReviewFinish = async (
    values: AppAccessRequestReviewFormValues
  ): Promise<boolean> => {
    if (!review?.record.id) {
      return false;
    }
    const payload = { id: review.record.id, remark: values.remark };
    try {
      const result =
        review.mode === 'approve'
          ? await approveAppAccessRequest(payload)
          : await rejectAppAccessRequest(payload);
      if (result.success) {
        message.success(t('app.operation_success'));
        setReview(undefined);
        actionRef.current?.reload();
        return true;
      }
      message.error(result.message || t('app.operation_failed'));
      return false;
    } catch {
      message.error(t('app.operation_failed'));
      return false;
    }
  };

  return (
    <PageContainer content={t('pages.app.access_request.desc')}>
      <ProTable<AppAccessRequestRow>
        columns={columns}
        actionRef={actionRef}
        request={async (params) => {
          try {
            const { list, total } = await getAppAccessRequestList({
              current: params.current,
              pageSize: params.pageSize,
              status: params.status as AppAccessRequestStatus | undefined,
              appName: params.appName as string | undefined,
              username: params.username as string | undefined
            });
            return { data: list, success: true, total };
          } catch {
            message.error(t('app.operation_failed'));
            return { data: [], success: false, total: 0 };
          }
        }}
        rowKey="id"
        search={{ labelWidth: 'auto' }}
        scroll={{ x: 1400 }}
        pagination={{ defaultPageSize: 10, showSizeChanger: true }}
        dateFormatter="string"
      />
      <ReviewModal
        open={review !== undefined}
        mode={review?.mode ?? 'approve'}
        onCancel={() => {
          setReview(undefined);
        }}
        onFinish={handleReviewFinish}
      />
    </PageContainer>
  );
};

export default AppAccessRequest;
