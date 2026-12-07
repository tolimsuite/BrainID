import type { ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';

import { useQrLogin } from '../hooks/use-qr-login';
import { QrPanel } from './qr-panel';

type QrLoginPanelProps = {
  notice: string | undefined;
  onSession: (session: BrainIdSession) => void;
  children?: ReactNode;
};

export function QrLoginPanel({ notice, onSession, children }: QrLoginPanelProps) {
  const qr = useQrLogin({ enabled: true, notice, onSession });

  return (
    <QrPanel
      image={qr.image}
      state={qr.state}
      message={qr.message}
      failed={qr.failed}
      onRefresh={qr.refresh}
    >
      {children}
    </QrPanel>
  );
}
