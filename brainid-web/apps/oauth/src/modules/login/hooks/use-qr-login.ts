import { useEffect, useRef, useState } from 'react';

import QRCode from 'qrcode';

import type { BrainIdSession } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';
import { QR_FAILED_STATES } from '../model';

type UseQrLoginOptions = {
  enabled: boolean;
  notice: string | undefined;
  onSession: (session: BrainIdSession) => void;
};

export function useQrLogin({ enabled, notice, onSession }: UseQrLoginOptions) {
  const [refreshNonce, setRefreshNonce] = useState(0);
  const [image, setImage] = useState('');
  const [state, setState] = useState('IDLE');
  const [message, setMessage] = useState('');
  const onSessionRef = useRef(onSession);
  onSessionRef.current = onSession;

  useEffect(() => {
    if (notice === 'unbound') {
      toast.error(i18n.t('login.qrUnbound'), { id: 'qr-notice', duration: 8000 });
    }
    if (notice === 'unavailable') {
      toast.error(i18n.t('login.qrUnavailable'), { id: 'qr-notice', duration: 8000 });
    }
  }, [notice]);

  useEffect(() => {
    if (notice || !enabled) {
      return undefined;
    }

    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const poll = async (ticket: string, pollToken: string) => {
      if (cancelled) {
        return;
      }
      try {
        const result = await authClient.qrStatus(ticket, pollToken);
        if (cancelled) {
          return;
        }
        if ('session' in result && result.session) {
          setState('AUTHORIZED');
          onSessionRef.current(result.session);
          return;
        }
        setState(result.status ?? 'PENDING');
        setMessage(result.message ?? '');
        if (QR_FAILED_STATES.includes(result.status ?? '')) {
          return;
        }
        timer = setTimeout(() => void poll(ticket, pollToken), 2000);
      } catch (qrError) {
        if (cancelled) {
          return;
        }
        setState('FAILED');
        setMessage(describeError(qrError, i18n.t('login.qrFailed')));
      }
    };

    const start = async () => {
      setState('LOADING');
      setMessage('');
      setImage('');
      try {
        const ticket = await authClient.qrTicket();
        if (cancelled) {
          return;
        }
        if (!ticket.ticket || !ticket.pollToken || !ticket.scanUrl) {
          throw new Error(i18n.t('login.qrFailed'));
        }
        const nextImage = await QRCode.toDataURL(ticket.scanUrl, { margin: 1, width: 192 });
        if (cancelled) {
          return;
        }
        setImage(nextImage);
        setState('PENDING');
        void poll(ticket.ticket, ticket.pollToken);
      } catch (qrError) {
        if (cancelled) {
          return;
        }
        setState('UNAVAILABLE');
        setMessage(describeError(qrError, i18n.t('login.qrFailed')));
      }
    };

    void start();
    return () => {
      cancelled = true;
      if (timer) {
        clearTimeout(timer);
      }
    };
  }, [enabled, notice, refreshNonce]);

  return {
    image,
    state,
    message,
    failed: QR_FAILED_STATES.includes(state),
    refresh: () => setRefreshNonce((value) => value + 1)
  };
}
