import { useEffect, useRef } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { useSession } from '../../../store/session';
import { buildOAuthLoginUrl } from '../../../utils/oauth';

export function useLoginRedirect() {
  const { session } = useSession();
  const navigate = useNavigate();
  const redirecting = useRef(false);
  const oauthLoginUrl = buildOAuthLoginUrl();

  useEffect(() => {
    if (session) {
      void navigate({ to: '/', replace: true });
      return;
    }
    if (!oauthLoginUrl || redirecting.current) {
      return;
    }
    redirecting.current = true;
    window.location.replace(oauthLoginUrl);
  }, [navigate, session, oauthLoginUrl]);

  return { oauthLoginUrl };
}
