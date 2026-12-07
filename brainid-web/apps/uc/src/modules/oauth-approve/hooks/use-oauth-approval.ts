import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type OauthApproval } from '../../../utils/uc-api';

export type OauthApprovalController = {
  approval: OauthApproval | null;
  selected: Set<string>;
  busy: boolean;
  loadFailed: boolean;
  toggle: (scope: string, checked: boolean) => void;
  submit: (approved: boolean, scopeOverride?: Set<string>) => Promise<void>;
  retry: () => void;
};

export function useOauthApproval(oauthApproval: string): OauthApprovalController {
  const { t } = useI18n();
  const [approval, setApproval] = useState<OauthApproval | null>(null);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [busy, setBusy] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  useEffect(() => {
    if (!oauthApproval) {
      return;
    }
    setLoadFailed(false);
    void (async () => {
      try {
        const data = await ucApi.approval(oauthApproval);
        setApproval(data);
        setSelected(new Set(data.scopes));
        if (data.approvalPrompt === 'auto') {
          void submit(true, new Set(data.scopes));
        }
      } catch (error) {
        setLoadFailed(true);
        toast.error(describeError(error, i18n.t('approval.loadFailed')), {
          id: 'approval-load',
          duration: 8000
        });
      }
    })();
  }, [loadNonce, oauthApproval]);

  function toggle(scope: string, checked: boolean) {
    setSelected((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(scope);
      } else {
        next.delete(scope);
      }
      return next;
    });
  }

  async function submit(approved: boolean, scopeOverride?: Set<string>) {
    if (!oauthApproval || busy) {
      return;
    }
    setBusy(true);
    try {
      const scopes = [...(scopeOverride ?? selected)];
      const redirect = await ucApi.approve(oauthApproval, approved, scopes);
      if (redirect) {
        window.location.assign(redirect);
        return;
      }
      throw new Error('Approval was rejected');
    } catch (error) {
      toast.error(describeError(error, t('approval.invalid')), {
        id: 'approval-submit',
        duration: 8000
      });
      setBusy(false);
    }
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return { approval, selected, busy, loadFailed, toggle, submit, retry };
}
