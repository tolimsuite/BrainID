import { useTranslation } from '@brainid/site-i18n/react';
import type { UserGroupResult } from '@brainid/api-client';
import { Alert, App, Button, Card, Space } from 'antd';
import { useEffect, useMemo, useState } from 'react';
import type { ReactElement } from 'react';

import {
  RuleEditor,
  RulePreview,
  RuleSummary,
  areRulesEqual,
  readApiErrorMessage,
  toRule
} from '../../../user-group-rule';
import type { RuleGroup } from '../../../user-group-rule';
import { updateUserGroupRule } from '../../../user-list/requests';
import RuleHistory from '../rule-history';

export interface RuleConfigProps {
  detail: UserGroupResult;
  canManage?: boolean;
  onSaved: () => void;
}

export const RuleConfig = ({
  detail,
  canManage = false,
  onSaved
}: RuleConfigProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const savedRule = useMemo(() => toRule(detail.filterRule), [detail.filterRule]);
  const [draft, setDraft] = useState<RuleGroup>(() => toRule(detail.filterRule));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string>();
  const [saved, setSaved] = useState(false);
  const [historyVersion, setHistoryVersion] = useState(0);
  const dirty = !areRulesEqual(draft, savedRule);

  useEffect(() => {
    setDraft(toRule(detail.filterRule));
    setSaved(false);
    setError(undefined);
  }, [detail.id]);

  const handleSave = async (): Promise<void> => {
    if (!dirty) {
      return;
    }
    setSaving(true);
    setError(undefined);
    try {
      const response = await updateUserGroupRule(detail.id ?? '', draft);
      if (response.success) {
        setSaved(true);
        message.success(t('pages.account.user_group_detail.rule.saved'));
        onSaved();
        setHistoryVersion((version) => version + 1);
      } else {
        setError(response.message ?? t('pages.account.user_group_detail.rule.save_failed'));
      }
    } catch (reason) {
      setError(
        readApiErrorMessage(reason) ?? t('pages.account.user_group_detail.rule.save_failed')
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <Space orientation="vertical" size="middle" style={{ width: '100%' }}>
      {detail.enabled === false && (
        <Alert
          type="warning"
          showIcon
          title={t('pages.account.user_group_detail.rule.disabled_hint')}
        />
      )}
      <Card size="small" title={t('pages.account.user_group_detail.rule.summary_title')}>
        <RuleSummary rule={savedRule} />
      </Card>
      {canManage && (
        <Card size="small" title={t('pages.account.user_group_detail.rule.edit_title')}>
          <Space orientation="vertical" size="middle" style={{ width: '100%' }}>
            <RuleEditor value={draft} onChange={setDraft} />
            <RulePreview rule={draft} />
            {error && <Alert type="error" showIcon title={error} />}
            {saved && (
              <Alert
                type="success"
                showIcon
                title={t('pages.account.user_group_detail.rule.saved')}
              />
            )}
            <Button
              type="primary"
              loading={saving}
              disabled={!dirty}
              onClick={() => void handleSave()}
            >
              {t('pages.account.user_group_detail.rule.save')}
            </Button>
          </Space>
        </Card>
      )}
      <RuleHistory key={historyVersion} id={detail.id ?? ''} />
    </Space>
  );
};

export default RuleConfig;
