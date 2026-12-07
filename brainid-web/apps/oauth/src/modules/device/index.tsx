import { useMemo } from 'react';

import { useRouterState } from '@tanstack/react-router';

import { OAuthShell } from '../../components/oauth-shell';
import { readDeviceUserCode } from '../../utils/device';
import { ApprovalCard } from './components/approval-card';
import { DecisionResult } from './components/decision-result';
import { DeviceCodeEntry } from './components/device-code-entry';
import { DeviceHeader } from './components/device-header';
import { DeviceChecking, DeviceLoadError } from './components/device-status';
import { useDeviceApproval } from './hooks/use-device-approval';

export function DevicePage() {
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const userCode = useMemo(() => readDeviceUserCode(searchStr), [searchStr]);
  const device = useDeviceApproval(userCode);

  if (!userCode) {
    return <DeviceCodeEntry onBackToSignIn={device.backToSignIn} />;
  }

  if (device.checking) {
    return <DeviceChecking />;
  }

  if (device.loadError) {
    return (
      <DeviceLoadError
        message={device.loadError}
        onRetry={device.retry}
        onUseAnotherCode={device.useAnotherCode}
        onBackToSignIn={device.backToSignIn}
      />
    );
  }

  if (!device.approval) {
    return null;
  }

  const status =
    device.decision ?? (device.approval.status ? device.approval.status.toUpperCase() : 'PENDING');

  if (status !== 'PENDING') {
    return (
      <DecisionResult
        status={status}
        onBackToSignIn={device.backToSignIn}
        onUseAnotherCode={device.useAnotherCode}
      />
    );
  }

  return (
    <OAuthShell>
      <div className="space-y-6">
        <DeviceHeader />
        <ApprovalCard
          userCode={userCode}
          approval={device.approval}
          account={device.account}
          submitting={device.submitting}
          onApprove={() => void device.submitDecision(true)}
          onDeny={() => void device.submitDecision(false)}
          onBackToSignIn={device.backToSignIn}
        />
      </div>
    </OAuthShell>
  );
}
